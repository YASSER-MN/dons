package fr.uca.dons.listing.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.PublishedListings;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestUsers;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "server.servlet.context-path=/dons")
class ListingCreateFormUnderContextPathTest extends FunctionalTest {

  private static final Pattern FORM = Pattern.compile("<form .*?</form>", Pattern.DOTALL);
  private static final Pattern LISTING_ID = Pattern.compile("/([0-9a-f-]{36})$");

  private final PublishedListings published = new PublishedListings();

  @Test
  @Req({"T-06", "F-01"})
  void returnsTheFormWithItsActionUnderTheContextPath() {
    String form = contract.path("listing-create-form");

    Http.Response page =
        http.get(form, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, camille());

    assertThat(form).startsWith("/dons/");
    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    List<String> forms = FORM.matcher(page.body()).results().map(MatchResult::group).toList();
    assertThat(forms)
        .singleElement()
        .asString()
        .startsWith("<form method=\"post\" action=\"" + http.url(form) + "\">");
  }

  @Test
  @Req({"T-06", "H-03"})
  void returns303ToTheNewListingUnderTheContextPathWhenTheFormIsValid() {
    String form = contract.path("listing-create-form");
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);

    Http.Response answer =
        http.send(
            HttpMethod.POST,
            form,
            TestUsers.fields(
                "_csrf",
                open.token(),
                "title",
                "Pouf publié sous un préfixe",
                "description",
                "Un pouf en cuir.",
                "condition",
                "good",
                "zone",
                "63",
                "delivery",
                "hand",
                "keywords",
                "pouf"),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.COOKIE,
            authCookie + "; " + open.cookie());

    assertThat(answer.code()).isEqualTo(303);
    String location = published.add(answer.header(HttpHeaders.LOCATION));
    Matcher id = LISTING_ID.matcher(location);
    assertThat(id.find()).as("the id at the end of " + location).isTrue();
    assertThat(location).isEqualTo(http.url(contract.path("listing", id.group(1))));
    assertThat(location).contains("/dons/");
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.body()).isEmpty();
    Http.Response page = http.get(location, HttpHeaders.ACCEPT, BROWSER_ACCEPT);
    assertThat(page.code()).isEqualTo(200);
    assertThat(page.body()).contains("<h1>Pouf publié sous un préfixe</h1>");
  }

  @AfterEach
  void deleteThePublishedListings() {
    published.deleteAll(http, TestUsers.CAMILLE);
  }

  private String camille() {
    return TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE));
  }
}
