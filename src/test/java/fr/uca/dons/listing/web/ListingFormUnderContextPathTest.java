package fr.uca.dons.listing.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestUsers;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;

// Not a subclass of the form test: every context of the test run shares one database, and the
// listings that the form test marks given or deletes cannot be written a second time.
@TestPropertySource(properties = "server.servlet.context-path=/dons")
class ListingFormUnderContextPathTest extends FunctionalTest {

  private static final Pattern FORM = Pattern.compile("<form .*?</form>", Pattern.DOTALL);
  private static final Pattern VERSION_FIELD =
      Pattern.compile("<input type=\"hidden\" name=\"version\" value=\"([^\"]*)\">");

  @Test
  @Req({"T-06", "F-13"})
  void returnsTheEditFormAndTheDeleteFormWithTheirActionUnderTheContextPath() {
    String form = contract.path("listing-edit-form", TestListings.BICYCLE_ID);

    Http.Response page =
        http.get(form, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, camille());

    assertThat(form).startsWith("/dons/");
    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    List<String> forms = FORM.matcher(page.body()).results().map(MatchResult::group).toList();
    assertThat(forms)
        .hasSize(2)
        .allSatisfy(each ->
            assertThat(each)
                .startsWith("<form method=\"post\" action=\"" + http.url(form) + "\">"));
  }

  @Test
  @Req({"T-06", "H-03"})
  void returns303ToTheListingUnderTheContextPathWhenTheFormIsValid() {
    String form = contract.path("listing-edit-form", TestListings.EDITED_ID);
    String listing = contract.path("listing", TestListings.EDITED_ID);
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);

    Http.Response answer =
        post(
            form,
            authCookie + "; " + open.cookie(),
            "_csrf",
            open.token(),
            "version",
            version(open.page()),
            "title",
            "Chaise pliante, envoyée sous un préfixe",
            "description",
            "Une chaise pliante en bois.",
            "condition",
            "good",
            "zone",
            "63",
            "delivery",
            "hand",
            "keywords",
            "chaise",
            "_given",
            "on");

    assertThat(listing).startsWith("/dons/");
    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.header(HttpHeaders.LOCATION)).isEqualTo(http.url(listing));
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.body()).isEmpty();
    Http.Response page = http.get(listing, HttpHeaders.ACCEPT, BROWSER_ACCEPT);
    assertThat(page.code()).isEqualTo(200);
    assertThat(page.body()).contains("<h1>Chaise pliante, envoyée sous un préfixe</h1>");
  }

  @Test
  @Req({"T-06", "F-13"})
  void returns303ToTheRootUnderTheContextPathWhenActionIsDelete() {
    String form =
        contract.path("listing-edit-form", TestListings.FORM_TO_DELETE_UNDER_CONTEXT_PATH_ID);
    String listing = contract.path("listing", TestListings.FORM_TO_DELETE_UNDER_CONTEXT_PATH_ID);
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);

    Http.Response answer =
        post(
            form,
            authCookie + "; " + open.cookie(),
            "_csrf",
            open.token(),
            "version",
            version(open.page()),
            "action",
            "delete");

    assertThat(contract.path("root")).startsWith("/dons");
    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.header(HttpHeaders.LOCATION)).isEqualTo(http.url(contract.path("root")));
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.body()).isEmpty();
    Http.Response page = http.get(listing, HttpHeaders.ACCEPT, BROWSER_ACCEPT);
    assertThat(page.code()).isEqualTo(410);
  }

  private String camille() {
    return TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE));
  }

  /** Sends a form as a browser does. The fields are name and value pairs. */
  private Http.Response post(String path, String cookies, String... fields) {
    return http.send(
        HttpMethod.POST,
        path,
        TestUsers.fields(fields),
        HttpHeaders.CONTENT_TYPE,
        MediaType.APPLICATION_FORM_URLENCODED_VALUE,
        HttpHeaders.ACCEPT,
        BROWSER_ACCEPT,
        HttpHeaders.COOKIE,
        cookies);
  }

  private static String version(String page) {
    Matcher field = VERSION_FIELD.matcher(page);
    assertThat(field.find()).as("the hidden version field").isTrue();
    return field.group(1);
  }
}
