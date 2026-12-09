package fr.uca.dons.identity.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestUsers;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

class LogoutTest extends FunctionalTest {

  @Test
  @Req({"F-14", "S-02"})
  void deletesTheAuthCookieAndTheCsrfCookieAndAnswers303ToTheRoot() {
    String authCookie = authCookie();
    TestUsers.OpenForm open = TestUsers.openLoginForm(http, contract);

    Http.Response answer =
        http.send(
            HttpMethod.POST,
            logout(),
            TestUsers.fields("_csrf", open.token()),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.COOKIE,
            authCookie + "; " + open.cookie());

    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.header(HttpHeaders.LOCATION)).isEqualTo(http.url(contract.path("root")));
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.body()).isEmpty();
    assertThat(answer.headerValues(HttpHeaders.SET_COOKIE))
        .hasSize(2)
        .anySatisfy(cookie ->
            assertThat(cookie)
                .startsWith(Http.AUTH_COOKIE + "=; ")
                .contains("Expires=Thu, 01 Jan 1970"))
        .anySatisfy(cookie ->
            assertThat(cookie)
                .startsWith(Http.CSRF_COOKIE + "=; ")
                .contains("Expires=Thu, 01 Jan 1970"));
  }

  @Test
  @Req({"F-14", "S-02"})
  void logsOutAnAnonymousRequestWithAValidToken() {
    TestUsers.OpenForm open = TestUsers.openLoginForm(http, contract);

    Http.Response answer =
        http.send(
            HttpMethod.POST,
            logout(),
            TestUsers.fields("_csrf", open.token()),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.COOKIE,
            open.cookie());

    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.header(HttpHeaders.LOCATION)).isEqualTo(http.url(contract.path("root")));
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.body()).isEmpty();
    assertThat(answer.headerValues(HttpHeaders.SET_COOKIE))
        .noneMatch(cookie -> cookie.startsWith(Http.AUTH_COOKIE + "="))
        .anySatisfy(cookie ->
            assertThat(cookie)
                .startsWith(Http.CSRF_COOKIE + "=; ")
                .contains("Expires=Thu, 01 Jan 1970"));
  }

  @Test
  @Req({"F-14", "S-08"})
  void clearsAnInvalidAuthCookieAndAnswers303() {
    TestUsers.OpenForm open = TestUsers.openLoginForm(http, contract);

    Http.Response answer =
        http.send(
            HttpMethod.POST,
            logout(),
            TestUsers.fields("_csrf", open.token()),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.COOKIE,
            Http.AUTH_COOKIE + "=not-a-valid-token; " + open.cookie());

    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.header(HttpHeaders.LOCATION)).isEqualTo(http.url(contract.path("root")));
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.body()).isEmpty();
    assertThat(answer.headerValues(HttpHeaders.SET_COOKIE))
        .filteredOn(cookie -> cookie.startsWith(Http.AUTH_COOKIE + "="))
        .singleElement()
        .satisfies(cookie ->
            assertThat(cookie)
                .startsWith(Http.AUTH_COOKIE + "=; ")
                .contains("Expires=Thu, 01 Jan 1970"));
  }

  @Test
  @Req("S-02")
  void returns403WhenThePostCarriesNoToken() {
    Http.Response answer =
        http.send(
            HttpMethod.POST,
            logout(),
            "",
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.COOKIE,
            authCookie());

    assertThat(answer.code()).isEqualTo(403);
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.headerValues(HttpHeaders.SET_COOKIE))
        .as("the user stays logged in")
        .noneMatch(cookie -> cookie.startsWith(Http.AUTH_COOKIE + "="));
    assertThat(answer.body()).contains("<h1>Interdit</h1>");
  }

  @Test
  @Req({"F-14", "S-02"})
  void logsOutWithTheFormOfTheRootPage() {
    String authCookie = authCookie();
    TestUsers.OpenForm open =
        TestUsers.openForm(http, contract.path("root"), HttpHeaders.COOKIE, authCookie);

    Http.Response answer =
        http.send(
            HttpMethod.POST,
            logout(),
            TestUsers.fields("_csrf", open.token()),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.COOKIE,
            authCookie + "; " + open.cookie());

    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.header(HttpHeaders.LOCATION)).isEqualTo(http.url(contract.path("root")));
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.body()).isEmpty();
    assertThat(answer.headerValues(HttpHeaders.SET_COOKIE))
        .anySatisfy(cookie ->
            assertThat(cookie)
                .startsWith(Http.AUTH_COOKIE + "=; ")
                .contains("Expires=Thu, 01 Jan 1970"));
  }

  @Test
  @Req({"S-02", "H-06"})
  void returns403BeforeThe415WhenANonFormPostCarriesTheAuthCookieAndNoCsrfToken() {
    Http.Response answer =
        http.send(
            HttpMethod.POST,
            logout(),
            "{}",
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.COOKIE,
            authCookie());

    assertThat(answer.code()).isEqualTo(403);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.headerValues(HttpHeaders.SET_COOKIE))
        .as("the user stays logged in")
        .noneMatch(cookie -> cookie.startsWith(Http.AUTH_COOKIE + "="));
    assertThat(answer.body()).contains("\"status\":403", "\"title\":\"Interdit\"");
  }

  @Test
  @Req({"F-14", "H-06"})
  void returns415WhenANonFormPostCarriesHttpBasicAndNoAuthCookie() {
    Http.Response answer =
        http.send(
            HttpMethod.POST,
            logout(),
            "{}",
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(answer.code()).isEqualTo(415);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.headerValues(HttpHeaders.SET_COOKIE)).isEmpty();
    assertThat(answer.body())
        .contains("\"status\":415", "\"title\":\"Type de média non pris en charge\"");
  }

  @Test
  @Req("H-04")
  void returns405WithAllowPostOptionsOnPutWithNoCredentials() {
    Http.Response answer = http.send(HttpMethod.PUT, logout(), null);

    assertThat(answer.code()).isEqualTo(405);
    assertThat(answer.header(HttpHeaders.ALLOW).split(", ?"))
        .containsExactlyInAnyOrder("POST", "OPTIONS");
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
  }

  @Test
  @Req("S-02")
  void returns403OnPutWithTheAuthCookieAndNoCsrfToken() {
    Http.Response answer =
        http.send(HttpMethod.PUT, logout(), null, HttpHeaders.COOKIE, authCookie());

    assertThat(answer.code()).isEqualTo(403);
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
  }

  private String authCookie() {
    return TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE));
  }

  private String logout() {
    return contract.path("logout");
  }
}
