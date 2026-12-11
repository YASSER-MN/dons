package fr.uca.dons.listing.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.listing.application.ConcurrentWrite;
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
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

/** Another write of the listing commits after the form POST read it and before it saves. */
@Import(ConcurrentWrite.class)
class ListingFormRaceTest extends FunctionalTest {

  private static final Pattern FORM = Pattern.compile("<form .*?</form>", Pattern.DOTALL);
  private static final Pattern VERSION_FIELD =
      Pattern.compile("<input type=\"hidden\" name=\"version\" value=\"([^\"]*)\">");

  @Test
  @Req("H-09")
  void returns409WithTheSubmittedValuesWhenAnotherWriteCommitsBeforeTheSave() {
    String form = contract.path("listing-edit-form", TestListings.RACED_ID);
    String listing = contract.path("listing", TestListings.RACED_ID);
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);
    String readVersion = version(open.page());

    Http.Response answer =
        post(
            form,
            authCookie + "; " + open.cookie(),
            "_csrf",
            open.token(),
            "version",
            readVersion,
            "title",
            "Coussin brodé",
            "description",
            "Un coussin en lin, brodé à la main.",
            "condition",
            "very-good",
            "zone",
            "15",
            "delivery",
            "shipping",
            "keywords",
            "coussin",
            "_given",
            "on");

    assertThat(answer.code()).isEqualTo(409);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(answer.body())
        .contains(
            "<ul role=\"alert\">\n"
                + "<li>Cette annonce a changé depuis l&#39;ouverture du formulaire. Vérifiez vos"
                + " valeurs, puis enregistrez de nouveau.</li>\n"
                + "</ul>",
            "<input id=\"title\" name=\"title\" value=\"Coussin brodé\"",
            " required>Un coussin en lin, brodé à la main.</textarea>",
            "<option value=\"very-good\" selected>Très bon état</option>",
            "<option value=\"15\" selected>Cantal (15)</option>",
            "<option value=\"shipping\" selected>Envoi possible</option>",
            "<input id=\"keywords\" name=\"keywords\" value=\"coussin\">");
    String edit = forms(answer.body()).getFirst();
    assertThat(TestUsers.CSRF_FIELD.matcher(edit).find()).as("the hidden CSRF field").isTrue();
    String currentVersion =
        version(
            http.get(form, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, authCookie)
                .body());
    assertThat(version(edit)).isEqualTo(currentVersion).isNotEqualTo(readVersion);
    assertThat(http.get(listing, HttpHeaders.ACCEPT, BROWSER_ACCEPT).body())
        .contains("<h1>Coussin</h1>")
        .doesNotContain("Coussin brodé");
  }

  @Test
  @Req({"F-13", "H-09"})
  void returns409WithTheDeleteFormWhenAnotherWriteCommitsBeforeTheDeletion() {
    String form = contract.path("listing-edit-form", TestListings.RACED_ID);
    String listing = contract.path("listing", TestListings.RACED_ID);
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);
    String readVersion = version(open.page());

    Http.Response answer =
        post(
            form,
            authCookie + "; " + open.cookie(),
            "_csrf",
            open.token(),
            "version",
            readVersion,
            "action",
            "delete");

    assertThat(answer.code()).isEqualTo(409);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(answer.body())
        .contains(
            "<ul role=\"alert\">\n"
                + "<li>Cette annonce a changé depuis l&#39;ouverture du formulaire. Relisez-la"
                + " avant de la supprimer.</li>\n"
                + "</ul>",
            "<input id=\"title\" name=\"title\" value=\"Coussin\"");
    List<String> forms = forms(answer.body());
    assertThat(forms).hasSize(2);
    String currentVersion =
        version(
            http.get(form, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, authCookie)
                .body());
    assertThat(currentVersion).isNotEqualTo(readVersion);
    assertThat(forms.get(1))
        .containsOnlyOnce(
            "<input type=\"hidden\" name=\"version\" value=\"" + currentVersion + "\">")
        .containsOnlyOnce("<input type=\"hidden\" name=\"action\" value=\"delete\">");
    assertThat(TestUsers.CSRF_FIELD.matcher(forms.get(1)).find())
        .as("the hidden CSRF field")
        .isTrue();
    Http.Response page = http.get(listing, HttpHeaders.ACCEPT, BROWSER_ACCEPT);
    assertThat(page.code()).isEqualTo(200);
    assertThat(page.body()).contains("<h1>Coussin</h1>");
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

  private static List<String> forms(String body) {
    return FORM.matcher(body).results().map(MatchResult::group).toList();
  }

  private static String version(String page) {
    Matcher field = VERSION_FIELD.matcher(page);
    assertThat(field.find()).as("the hidden version field").isTrue();
    return field.group(1);
  }
}
