package fr.uca.dons.identity.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestUsers;
import java.net.URI;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.web.util.UriComponentsBuilder;

// Not a subclass of the login test: that test holds the cookie path and the public root of an
// application with no context path as literals.
@TestPropertySource(properties = "server.servlet.context-path=/dons")
class LoginUnderContextPathTest extends FunctionalTest {

  @Test
  @Req({"T-06", "F-14"})
  void returnsTheFormWithItsActionUnderTheContextPath() {
    Http.Response page = http.get(login(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(login()).startsWith("/dons/");
    assertThat(page.body())
        .containsOnlyOnce("<form method=\"post\" action=\"" + http.url(login()) + "\">");
    assertThat(page.header(HttpHeaders.SET_COOKIE))
        .startsWith(Http.CSRF_COOKIE + "=")
        .contains("; Path=/dons");
  }

  @Test
  @Req({"T-06", "S-08"})
  void setsTheAuthCookieForTheContextPathAndRedirectsToTheRootUnderIt() {
    Http.Response answer = TestUsers.login(http, contract, TestUsers.CAMILLE);

    assertThat(answer.code()).isEqualTo(303);
    String location = answer.header(HttpHeaders.LOCATION);
    assertThat(URI.create(location).getPath()).isEqualTo("/dons/");
    assertThat(location).isEqualTo(http.url(contract.path("root")));
    assertThat(answer.headerValues(HttpHeaders.SET_COOKIE))
        .filteredOn(cookie -> cookie.startsWith(Http.AUTH_COOKIE + "="))
        .singleElement()
        .asString()
        .contains("; Path=/dons", "; HttpOnly", "; SameSite=Lax");

    Http.Response me =
        http.get(contract.path("me"), HttpHeaders.COOKIE, TestUsers.authCookie(answer));

    assertThat(me.code()).as("the cookie is accepted").isEqualTo(307);
  }

  @Test
  @Req({"T-06", "S-06", "H-12"})
  void leadsABrowserFromAProtectedResourceToTheLoginAndBack() {
    String me = contract.path("me");

    Http.Response refused = http.get(me, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(refused.code()).isEqualTo(303);
    URI loginPage = URI.create(refused.header(HttpHeaders.LOCATION));
    assertThat(loginPage.getPath()).isEqualTo(login());
    assertThat(loginPage.getRawQuery()).isEqualTo("ref=%2Fdons%2Fme");

    TestUsers.OpenForm open = TestUsers.openLoginForm(http, contract);
    Http.Response answer =
        http.send(
            HttpMethod.POST,
            UriComponentsBuilder.fromPath(login())
                .query(loginPage.getQuery())
                .build()
                .toUriString(),
            TestUsers.fields(
                "_csrf",
                open.token(),
                "remember-me",
                "true",
                "username",
                TestUsers.CAMILLE.username(),
                "password",
                TestUsers.CAMILLE.password()),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.COOKIE,
            open.cookie());

    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.header(HttpHeaders.LOCATION)).isEqualTo(http.url(me));
  }

  private String login() {
    return contract.path("login");
  }
}
