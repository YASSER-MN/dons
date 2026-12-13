package fr.uca.dons.identity.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestUsers;
import java.net.URI;
import java.util.regex.Matcher;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

class RegistrationFormTest extends FunctionalTest {

  @Test
  @Req({"F-14", "S-02"})
  void returnsTheFormWithNoStoreAndACsrfToken() {
    Http.Response page = http.get(form(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(page.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(page.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(page.body())
        .contains("<html lang=\"fr\">", "<h1>Inscription</h1>")
        .containsOnlyOnce("<h1>")
        .containsOnlyOnce("<form method=\"post\" action=\"" + http.url(form()) + "\">")
        .contains(
            "<label for=\"username\">Identifiant</label>",
            "<input id=\"username\" name=\"username\" value=\"\"",
            "<label for=\"displayName\">Nom affiché</label>",
            "<input id=\"displayName\" name=\"displayName\" value=\"\"",
            "<label for=\"password\">Mot de passe</label>",
            "<input id=\"password\" name=\"password\" type=\"password\"",
            "<button type=\"submit\">Créer le compte</button>");

    Matcher field = TestUsers.CSRF_FIELD.matcher(page.body());
    assertThat(field.find()).as("the hidden CSRF field").isTrue();
    assertThat(field.group(1)).isNotBlank();
    assertThat(page.headerValues(HttpHeaders.SET_COOKIE))
        .singleElement()
        .asString()
        .startsWith(Http.CSRF_COOKIE + "=");
  }

  @Test
  @Req({"H-02", "H-03"})
  void returns303ToTheNewProfileWhenTheFormIsValid() {
    Http.Response answer = post(openForm(), "victor", "Victor Hugo", "miserables-1862");

    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.body()).isEmpty();
    assertThat(answer.headerValues(HttpHeaders.SET_COOKIE))
        .noneMatch(cookie -> cookie.startsWith(Http.AUTH_COOKIE));
    String location = answer.header(HttpHeaders.LOCATION);
    String profile = URI.create(location).getPath();
    assertThat(location).isEqualTo(http.url(profile));
    assertThat(contract.variables("user", profile)).containsOnlyKeys("id");

    Http.Response stored = http.get(profile, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(stored.code()).isEqualTo(200);
    assertThat(stored.body()).contains("<h1>Victor Hugo</h1>");
  }

  @Test
  @Req({"H-03", "S-01"})
  void returns422WithTheFormAndItsMessagesAndNoPassword() {
    Http.Response answer = post(openForm(), "Vi", "Victor Hugo", "hugo-62");

    assertThat(answer.code()).isEqualTo(422);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(answer.body())
        .containsOnlyOnce("<form method=\"post\" action=\"" + http.url(form()) + "\">")
        .contains(
            "<input id=\"username\" name=\"username\" value=\"Vi\"",
            "<input id=\"displayName\" name=\"displayName\" value=\"Victor Hugo\"")
        .containsSubsequence(
            "<li>L&#39;identifiant compte 3 à 30 caractères parmi les minuscules de a à z, les"
                + " chiffres, le tiret et le tiret bas.</li>",
            "<li>Le mot de passe compte 8 à 72 caractères.</li>")
        .doesNotContain("hugo-62");
    assertThat(TestUsers.CSRF_FIELD.matcher(answer.body()).find())
        .as("the hidden CSRF field")
        .isTrue();
  }

  @Test
  @Req("F-14")
  void returns422WithMessageWhenDisplayNameHoldsBellCharacter() {
    Http.Response answer =
        post(
            openForm(),
            "musset",
            "Alfred" + Character.toString(0x07) + " de Musset",
            "confession-1836");

    assertThat(answer.code()).isEqualTo(422);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(answer.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(answer.body())
        .containsOnlyOnce("<form method=\"post\" action=\"" + http.url(form()) + "\">")
        .contains(
            "<ul role=\"alert\">\n"
                + "<li>Le nom affiché tient sur une ligne, sans caractère de contrôle ni caractère"
                + " invalide.</li>\n"
                + "</ul>")
        .doesNotContain("confession-1836");

    Http.Response login =
        http.get(
            contract.path("root"),
            HttpHeaders.AUTHORIZATION,
            new TestUsers.Account("musset", "confession-1836").basic());
    assertThat(login.code()).as("no account was created").isEqualTo(401);
  }

  @Test
  @Req("T-10")
  void returnsTheFormAndItsMessagesInEnglish() {
    TestUsers.OpenForm open = openForm();

    Http.Response answer =
        http.send(
            HttpMethod.POST,
            form(),
            TestUsers.fields(
                "_csrf", open.token(), "username", "victor-2", "displayName", "", "password", "x"),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.ACCEPT_LANGUAGE,
            "en",
            HttpHeaders.COOKIE,
            open.cookie());

    assertThat(answer.code()).isEqualTo(422);
    assertThat(answer.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("en");
    assertThat(answer.body())
        .contains("<html lang=\"en\">", "<h1>Registration</h1>")
        .contains("<label for=\"username\">Username</label>")
        .containsSubsequence(
            "<li>The display name is required.</li>",
            "<li>The password has 8 to 72 characters.</li>");
  }

  @Test
  @Req("H-03")
  void returns409WithTheFormWhenTheUsernameIsTaken() {
    Http.Response answer =
        post(openForm(), TestUsers.CAMILLE.username(), "Camille Autre", "contemplations-1856");

    assertThat(answer.code()).isEqualTo(409);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(answer.body())
        .containsOnlyOnce("<form method=\"post\" action=\"" + http.url(form()) + "\">")
        .contains(
            "<input id=\"username\" name=\"username\" value=\"camille\"",
            "<input id=\"displayName\" name=\"displayName\" value=\"Camille Autre\"",
            "<li>Cet identifiant est déjà pris.</li>")
        .doesNotContain("contemplations-1856");
    assertThat(TestUsers.CSRF_FIELD.matcher(answer.body()).find())
        .as("the hidden CSRF field")
        .isTrue();
  }

  @Test
  @Req({"F-14", "H-06"})
  void returns415WhenThePostBodyIsJson() {
    Http.Response answer =
        http.send(
            HttpMethod.POST,
            form(),
            """
            {"username": "george", "displayName": "George", "password": "la-mare-au-diable"}
            """,
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE);

    assertThat(answer.code()).isEqualTo(415);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(answer.body())
        .contains("\"status\":415", "\"title\":\"Type de média non pris en charge\"")
        .doesNotContain("la-mare-au-diable");
  }

  @Test
  @Req("S-02")
  void returns403WhenTheFormCarriesNoToken() {
    Http.Response answer =
        http.send(
            HttpMethod.POST,
            form(),
            TestUsers.fields(
                "username", "alfred", "displayName", "Alfred", "password", "lorenzaccio-1834"),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT);

    assertThat(answer.code()).isEqualTo(403);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.body()).contains("<h1>Interdit</h1>").doesNotContain("lorenzaccio-1834");

    Http.Response login =
        http.get(
            contract.path("root"),
            HttpHeaders.AUTHORIZATION,
            new TestUsers.Account("alfred", "lorenzaccio-1834").basic());
    assertThat(login.code()).as("no account was created").isEqualTo(401);
  }

  @Test
  @Req("S-03")
  void escapesTheDisplayNameInTheForm() {
    Http.Response answer =
        post(openForm(), "\"><b>", "<script>alert(1)</script>", "notre-dame-1831");

    assertThat(answer.code()).isEqualTo(422);
    assertThat(answer.body())
        .contains(
            "name=\"username\" value=\"&quot;&gt;&lt;b&gt;\"",
            "name=\"displayName\" value=\"&lt;script&gt;alert(1)&lt;/script&gt;\"")
        .doesNotContain("<script>", "<b>");
  }

  private TestUsers.OpenForm openForm() {
    return TestUsers.openForm(http, form());
  }

  private Http.Response post(
      TestUsers.OpenForm open, String username, String displayName, String password) {
    return http.send(
        HttpMethod.POST,
        form(),
        TestUsers.fields(
            "_csrf",
            open.token(),
            "username",
            username,
            "displayName",
            displayName,
            "password",
            password),
        HttpHeaders.CONTENT_TYPE,
        MediaType.APPLICATION_FORM_URLENCODED_VALUE,
        HttpHeaders.ACCEPT,
        BROWSER_ACCEPT,
        HttpHeaders.COOKIE,
        open.cookie());
  }

  private String form() {
    return contract.path("user-create-form");
  }
}
