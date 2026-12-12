package fr.uca.dons.identity.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestUsers;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.regex.Matcher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponentsBuilder;

class LoginTest extends FunctionalTest {

  @Test
  @Req({"F-14", "S-02"})
  void returnsTheFormWithNoStoreAndTheHiddenRememberField() {
    Http.Response page = http.get(login(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(page.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(page.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(page.body())
        .contains("<html lang=\"fr\">", "<h1>Connexion</h1>")
        .containsOnlyOnce("<h1>")
        .containsOnlyOnce("<form method=\"post\" action=\"" + http.url(login()) + "\">")
        .containsOnlyOnce("<input type=\"hidden\" name=\"remember-me\" value=\"true\">")
        .contains(
            "<label for=\"username\">Identifiant</label>",
            "<input id=\"username\" name=\"username\" required autocomplete=\"username\">",
            "<label for=\"password\">Mot de passe</label>",
            "<input id=\"password\" name=\"password\" type=\"password\" required"
                + " autocomplete=\"current-password\">",
            "<button type=\"submit\">Se connecter</button>");

    Matcher field = TestUsers.CSRF_FIELD.matcher(page.body());
    assertThat(field.find()).as("the hidden CSRF field").isTrue();
    assertThat(field.group(1)).isNotBlank();
    assertThat(page.headerValues(HttpHeaders.SET_COOKIE))
        .singleElement()
        .asString()
        .startsWith(Http.CSRF_COOKIE + "=")
        .contains("; SameSite=Lax");
  }

  @Test
  @Req({"S-08", "F-14"})
  void setsOneAuthCookieHttpOnlySameSiteLaxFor7DaysAndAnswers303() {
    Http.Response answer = TestUsers.login(http, contract, TestUsers.CAMILLE);

    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.header(HttpHeaders.LOCATION)).isEqualTo(http.url(contract.path("root")));
    assertThat(answer.body()).isEmpty();
    assertThat(authCookieHeader(answer))
        .matches(Http.AUTH_COOKIE + "=[^;]+; .*")
        .contains("; Max-Age=604800", "; Path=/", "; HttpOnly", "; SameSite=Lax");
  }

  @Test
  @Req({"S-08", "H-10"})
  void acceptsTheAuthCookieOfALoginOnTheNextRequest() {
    Http.Response answer = TestUsers.login(http, contract, TestUsers.CAMILLE);

    Http.Response root =
        http.get(
            contract.path("root"),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.COOKIE,
            TestUsers.authCookie(answer));

    assertThat(root.code()).isEqualTo(200);
    assertThat(root.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-store");
    assertThat(root.headerValues(HttpHeaders.SET_COOKIE)).as("the cookie is accepted").isEmpty();
  }

  @Test
  @Req({"S-08", "T-05"})
  void setsTheSecureAttributeWhenTheRequestIsSecure() {
    Http.Response behindTheProxy =
        TestUsers.login(
            http,
            contract,
            TestUsers.CAMILLE,
            "X-Forwarded-Proto",
            "https",
            "X-Forwarded-Host",
            "dons.example");
    Http.Response plain = TestUsers.login(http, contract, TestUsers.CAMILLE);

    assertThat(behindTheProxy.code()).isEqualTo(303);
    assertThat(behindTheProxy.header(HttpHeaders.LOCATION)).isEqualTo("https://dons.example/");
    assertThat(authCookieHeader(behindTheProxy)).contains("; Secure", "; HttpOnly");
    assertThat(plain.code()).isEqualTo(303);
    assertThat(authCookieHeader(plain)).doesNotContain("Secure");
  }

  @Test
  @Req("S-02")
  void rotatesTheCsrfTokenAfterLogin() {
    TestUsers.OpenForm before = TestUsers.openLoginForm(http, contract);

    Http.Response answer = TestUsers.login(http, contract, before, TestUsers.CAMILLE);

    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.headerValues(HttpHeaders.SET_COOKIE))
        .filteredOn(cookie -> cookie.startsWith(Http.CSRF_COOKIE + "="))
        .singleElement()
        .asString()
        .startsWith(Http.CSRF_COOKIE + "=; ")
        .contains("Expires=Thu, 01 Jan 1970");
    TestUsers.OpenForm after = TestUsers.openLoginForm(http, contract);
    assertThat(after.cookie()).isNotEqualTo(before.cookie());
    assertThat(after.token()).isNotEqualTo(before.token());
  }

  @Test
  @Req("S-07")
  void returnsTheSameStatusLocationAndHeadersForAnUnknownUserAndAWrongPassword() {
    Http.Response unknownUser =
        TestUsers.login(
            http, contract, new TestUsers.Account("nobody", TestUsers.CAMILLE.password()));
    Http.Response wrongPassword =
        TestUsers.login(
            http,
            contract,
            new TestUsers.Account(TestUsers.CAMILLE.username(), "not-her-password"));

    String loginWithError =
        UriComponentsBuilder.fromUriString(http.url(login())).queryParam("error", "").toUriString();
    for (Http.Response answer : List.of(unknownUser, wrongPassword)) {
      assertThat(answer.code()).isEqualTo(303);
      assertThat(answer.header(HttpHeaders.LOCATION)).isEqualTo(loginWithError);
      assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
      assertThat(answer.headerValues(HttpHeaders.SET_COOKIE)).isEmpty();
      assertThat(answer.body()).isEmpty();
    }
    assertThat(withoutDate(unknownUser)).isEqualTo(withoutDate(wrongPassword));
  }

  @Test
  @Req({"F-14", "S-07"})
  void returns303ToTheLoginPageWithTheErrorWhenThePasswordIsLongerThan72Bytes() {
    // 36 characters of two bytes each: the longest password that the registration accepts.
    String password = "é".repeat(36);
    register("verlaine", password);

    Http.Response refused =
        TestUsers.login(http, contract, new TestUsers.Account("verlaine", password + "é"));

    assertTheFailedLogin(refused);
  }

  @Test
  @Req("F-14")
  void returns401WhenTheBasicPasswordIsLongerThan72Bytes() {
    String password = "é".repeat(36);
    TestUsers.Account mallarme = new TestUsers.Account("mallarme", password);
    register(mallarme.username(), password);

    Http.Response refused =
        http.get(contract.path("root"), HttpHeaders.AUTHORIZATION, mallarme.basic(password + "é"));

    assertThat(refused.code()).isEqualTo(401);
    assertThat(refused.header(HttpHeaders.WWW_AUTHENTICATE))
        .isEqualTo("Basic realm=\"dons\", charset=\"UTF-8\"");
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(refused.headerValues(HttpHeaders.SET_COOKIE)).isEmpty();
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
  }

  @Test
  @Req({"F-14", "S-07"})
  void returns303ToTheLoginPageWithTheErrorWhenThePasswordIsLongerThan72Characters() {
    String password = "g".repeat(72);
    register("rimbaud", password);

    Http.Response refused =
        TestUsers.login(http, contract, new TestUsers.Account("rimbaud", password + "g"));

    assertTheFailedLogin(refused);
  }

  @Test
  @Req({"F-14", "S-07"})
  void returns303ToTheLoginPageWithTheErrorWhenTheUsernameIsLongerThan30Characters() {
    Http.Response refused =
        TestUsers.login(
            http, contract, new TestUsers.Account("c".repeat(31), TestUsers.CAMILLE.password()));

    assertTheFailedLogin(refused);
  }

  private void register(String username, String password) {
    Http.Response registered =
        http.send(
            HttpMethod.POST,
            contract.path("users"),
            """
            {"username": "%s", "displayName": "Poète", "password": "%s"}
            """
                .formatted(username, password),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE);
    assertThat(registered.code()).isEqualTo(201);
  }

  private void assertTheFailedLogin(Http.Response refused) {
    assertThat(refused.code()).isEqualTo(303);
    assertThat(refused.header(HttpHeaders.LOCATION))
        .isEqualTo(
            UriComponentsBuilder.fromUriString(http.url(login()))
                .queryParam("error", "")
                .toUriString());
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.SET_COOKIE)).isEmpty();
    assertThat(refused.body()).isEmpty();
  }

  @Test
  @Req({"S-07", "F-14"})
  void returnsTheLoginPageWithOneFailureMessageWhenErrorIsSet() {
    Http.Response page =
        http.get(
            UriComponentsBuilder.fromPath(login()).queryParam("error", "").toUriString(),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(page.body())
        .containsOnlyOnce("<p role=\"alert\">Identifiant ou mot de passe incorrect.</p>");
  }

  @Test
  @Req("S-06")
  void keepsTheLocalRefInTheActionOfTheForm() {
    String ref = contract.path("user-create-form");

    Http.Response page = http.get(loginWith(ref), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(page.body())
        .containsOnlyOnce(
            // The template engine writes the equals sign as a character reference.
            "<form method=\"post\" action=\""
                + loginUrlWithEncodedRef(ref).build(true).toUriString().replace("=", "&#x3D;")
                + "\">");
  }

  @Test
  @Req("S-06")
  void redirectsToTheLocalRefAfterLogin() {
    String ref = contract.path("user-create-form");

    Http.Response answer = loginWithRef(ref, TestUsers.CAMILLE);

    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.header(HttpHeaders.LOCATION)).isEqualTo(http.url(ref));
    assertThat(answer.body()).isEmpty();
    assertThat(TestUsers.authCookie(answer)).startsWith(Http.AUTH_COOKIE + "=");
  }

  @Test
  @Req("S-06")
  void keepsTheLocalRefInTheLocationOfAFailedLogin() {
    String ref = contract.path("user-create-form");

    Http.Response failed =
        loginWithRef(ref, new TestUsers.Account(TestUsers.CAMILLE.username(), "not-her-password"));

    assertThat(failed.code()).isEqualTo(303);
    assertThat(failed.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(failed.header(HttpHeaders.LOCATION))
        .isEqualTo(loginUrlWithEncodedRef(ref).queryParam("error", "").build(true).toUriString());
    assertThat(failed.body()).isEmpty();
  }

  // RFC 3986 allows a slash in a query; the server writes it percent-encoded all the same.
  private UriComponentsBuilder loginUrlWithEncodedRef(String ref) {
    return UriComponentsBuilder.fromUriString(http.url(login()))
        .queryParam("ref", URLEncoder.encode(ref, StandardCharsets.UTF_8));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "https://evil.example/",
        "//evil.example",
        "/\\evil.example",
        "\\\\evil.example",
        "users/form",
        "/users\tform",
        "javascript:alert(1)"
      })
  @Req("S-06")
  void redirectsToTheRootWhenRefIsNotALocalPath(String ref) {
    Http.Response answer = loginWithRef(ref, TestUsers.CAMILLE);

    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.header(HttpHeaders.LOCATION)).isEqualTo(http.url(contract.path("root")));
    assertThat(TestUsers.authCookie(answer)).startsWith(Http.AUTH_COOKIE + "=");
  }

  @ParameterizedTest
  @ValueSource(strings = {"?x=a=b", "?a[0]=1"})
  @Req("S-06")
  void redirectsToThePathOfTheRefWhenItsQueryIsNotStrictlyEncoded(String query) {
    String path = contract.path("user-create-form");

    Http.Response answer = loginWithRef(path + query, TestUsers.CAMILLE);

    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.header(HttpHeaders.LOCATION)).isEqualTo(http.url(path));
    assertThat(answer.body()).isEmpty();
    assertThat(TestUsers.authCookie(answer)).startsWith(Http.AUTH_COOKIE + "=");
  }

  @Test
  @Req({"F-14", "H-06"})
  void returns415WhenThePostBodyIsJson() {
    Http.Response answer =
        http.send(
            HttpMethod.POST,
            login(),
            """
            {"username": "%s", "password": "%s"}
            """
                .formatted(TestUsers.CAMILLE.username(), TestUsers.CAMILLE.password()),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE);

    assertThat(answer.code()).isEqualTo(415);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.headerValues(HttpHeaders.SET_COOKIE))
        .noneMatch(cookie -> cookie.startsWith(Http.AUTH_COOKIE + "="));
    assertThat(answer.body())
        .contains("\"status\":415", "\"title\":\"Type de média non pris en charge\"")
        .doesNotContain(TestUsers.CAMILLE.password());
  }

  @Test
  @Req("S-02")
  void returns403WhenThePostCarriesNoToken() {
    Http.Response answer =
        http.send(
            HttpMethod.POST,
            login(),
            TestUsers.fields(
                "username", TestUsers.CAMILLE.username(), "password", TestUsers.CAMILLE.password()),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT);

    assertThat(answer.code()).isEqualTo(403);
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.headerValues(HttpHeaders.SET_COOKIE))
        .noneMatch(cookie -> cookie.startsWith(Http.AUTH_COOKIE + "="));
    assertThat(answer.body()).contains("<h1>Interdit</h1>");
  }

  @Test
  @Req("H-04")
  void returns405WithAllowGetHeadPostOptionsOnPutWithNoCredentials() {
    Http.Response answer = http.send(HttpMethod.PUT, login(), null);

    assertThat(answer.code()).isEqualTo(405);
    assertThat(answer.header(HttpHeaders.ALLOW).split(", ?"))
        .containsExactlyInAnyOrder("GET", "HEAD", "POST", "OPTIONS");
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
  }

  @Test
  @Req("S-02")
  void returns403OnPutWithTheAuthCookieAndNoCsrfToken() {
    String cookie = TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE));

    Http.Response answer = http.send(HttpMethod.PUT, login(), null, HttpHeaders.COOKIE, cookie);

    assertThat(answer.code()).isEqualTo(403);
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
  }

  @Test
  @Req("S-07")
  @ExtendWith(OutputCaptureExtension.class)
  void writesNoUsernameAndNoPasswordToTheLog(CapturedOutput output) {
    Http.Response unknownUser =
        TestUsers.login(http, contract, new TestUsers.Account("anatole-1844", "thibault-1881"));
    Http.Response wrongPassword =
        TestUsers.login(
            http, contract, new TestUsers.Account(TestUsers.DOMINIQUE.username(), "bergeret-1897"));
    Http.Response accepted = TestUsers.login(http, contract, TestUsers.DOMINIQUE);

    assertThat(unknownUser.header(HttpHeaders.LOCATION)).contains("error");
    assertThat(wrongPassword.header(HttpHeaders.LOCATION)).contains("error");
    assertThat(TestUsers.authCookie(accepted)).startsWith(Http.AUTH_COOKIE + "=");
    assertThat(output.getAll())
        .doesNotContain(
            "anatole-1844",
            "thibault-1881",
            TestUsers.DOMINIQUE.username(),
            "bergeret-1897",
            TestUsers.DOMINIQUE.password());
  }

  private Http.Response loginWithRef(String ref, TestUsers.Account account) {
    TestUsers.OpenForm open = TestUsers.openLoginForm(http, contract);
    return http.send(
        HttpMethod.POST,
        loginWith(ref),
        TestUsers.fields(
            "_csrf",
            open.token(),
            "remember-me",
            "true",
            "username",
            account.username(),
            "password",
            account.password()),
        HttpHeaders.CONTENT_TYPE,
        MediaType.APPLICATION_FORM_URLENCODED_VALUE,
        HttpHeaders.ACCEPT,
        BROWSER_ACCEPT,
        HttpHeaders.COOKIE,
        open.cookie());
  }

  // Not encoded: the HTTP client encodes the path that it gets.
  private String loginWith(String ref) {
    return UriComponentsBuilder.fromPath(login()).queryParam("ref", ref).build().toUriString();
  }

  private static HttpHeaders withoutDate(Http.Response answer) {
    HttpHeaders headers = new HttpHeaders();
    headers.addAll(answer.headers());
    headers.remove(HttpHeaders.DATE);
    return headers;
  }

  private static String authCookieHeader(Http.Response answer) {
    List<String> cookies =
        answer.headerValues(HttpHeaders.SET_COOKIE).stream()
            .filter(cookie -> cookie.startsWith(Http.AUTH_COOKIE + "="))
            .toList();
    assertThat(cookies).hasSize(1);
    return cookies.get(0);
  }

  private String login() {
    return contract.path("login");
  }
}
