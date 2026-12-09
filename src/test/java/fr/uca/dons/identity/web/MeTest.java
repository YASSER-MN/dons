package fr.uca.dons.identity.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestUsers;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponentsBuilder;

class MeTest extends FunctionalTest {

  @Test
  @Req({"H-12", "H-10"})
  void returns307ToTheProfileWithPrivateNoStore() {
    String cookie = TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE));

    Http.Response withCookie =
        http.get(me(), HttpHeaders.COOKIE, cookie, HttpHeaders.ACCEPT, BROWSER_ACCEPT);
    Http.Response withBasic = http.get(me(), HttpHeaders.AUTHORIZATION, TestUsers.CAMILLE.basic());
    Http.Response head = http.head(me(), HttpHeaders.AUTHORIZATION, TestUsers.CAMILLE.basic());

    for (Http.Response answer : List.of(withCookie, withBasic, head)) {
      assertThat(answer.code()).isEqualTo(307);
      assertThat(answer.header(HttpHeaders.LOCATION))
          .isEqualTo(http.url(contract.path("user", TestUsers.CAMILLE_ID)));
      assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL))
          .containsExactly("private, no-store");
      assertThat(answer.headerValues(HttpHeaders.ETAG)).isEmpty();
      assertThat(answer.body()).isEmpty();
    }
  }

  @Test
  @Req("H-12")
  void returns303ToTheLoginPageWithRefMeForABrowser() {
    Http.Response answer = http.get(me(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.header(HttpHeaders.LOCATION))
        .isEqualTo(loginWithRefMe(http.url(contract.path("login"))));
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.headerValues(HttpHeaders.WWW_AUTHENTICATE)).isEmpty();
    assertThat(answer.headerValues(HttpHeaders.SET_COOKIE)).isEmpty();
    assertThat(answer.body()).isEmpty();
  }

  @Test
  @Req({"H-12", "H-13"})
  void returns401WithWwwAuthenticateForAnApiClient() {
    Http.Response answer = http.get(me());

    assertThat(answer.code()).isEqualTo(401);
    assertThat(answer.header(HttpHeaders.WWW_AUTHENTICATE))
        .isEqualTo("Basic realm=\"dons\", charset=\"UTF-8\"");
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(answer.headerValues(HttpHeaders.SET_COOKIE)).isEmpty();
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(JsonPath.<Integer>read(answer.body(), "$.status")).isEqualTo(401);
    assertThat(JsonPath.<String>read(answer.body(), "$.title"))
        .isEqualTo("Authentification requise");
  }

  @Test
  @Req("H-12")
  void returns401AndNoRedirectWhenTheBasicPasswordIsWrong() {
    String wrong = TestUsers.CAMILLE.basic("not-the-password");

    Http.Response api = http.get(me(), HttpHeaders.AUTHORIZATION, wrong);
    Http.Response browser =
        http.get(me(), HttpHeaders.AUTHORIZATION, wrong, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    for (Http.Response answer : List.of(api, browser)) {
      assertThat(answer.code()).isEqualTo(401);
      assertThat(answer.header(HttpHeaders.WWW_AUTHENTICATE))
          .isEqualTo("Basic realm=\"dons\", charset=\"UTF-8\"");
      assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
      assertThat(answer.headerValues(HttpHeaders.LOCATION)).isEmpty();
    }
    assertThat(browser.body()).contains("<h1>Authentification requise</h1>");
  }

  @Test
  @Req("T-04")
  void setsNoCookieOnAnHttpBasicCall() {
    String camille = TestUsers.CAMILLE.basic();

    Http.Response me = http.get(me(), HttpHeaders.AUTHORIZATION, camille);
    Http.Response root = http.get(contract.path("root"), HttpHeaders.AUTHORIZATION, camille);

    assertThat(me.code()).isEqualTo(307);
    assertThat(me.headerValues(HttpHeaders.SET_COOKIE)).isEmpty();
    assertThat(root.code()).isEqualTo(200);
    assertThat(root.headerValues(HttpHeaders.SET_COOKIE)).isEmpty();
  }

  @Test
  @Req({"T-04", "S-08"})
  void setsNoCookieOnAnHttpBasicCallThatCarriesTheRememberParameter() {
    Http.Response root =
        http.get(
            UriComponentsBuilder.fromPath(contract.path("root"))
                .queryParam("remember-me", "true")
                .toUriString(),
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(root.code()).isEqualTo(200);
    assertThat(root.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-store");
    assertThat(root.headerValues(HttpHeaders.SET_COOKIE)).isEmpty();
  }

  @Test
  @Req("T-05")
  void returnsThePublicSchemeAndHostInLocationBehindAProxy() {
    Http.Response authenticated =
        http.get(
            me(),
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic(),
            "X-Forwarded-Proto",
            "https",
            "X-Forwarded-Host",
            "dons.example");
    Http.Response browser =
        http.get(
            me(),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            "X-Forwarded-Proto",
            "https",
            "X-Forwarded-Host",
            "dons.example");

    assertThat(authenticated.code()).isEqualTo(307);
    assertThat(authenticated.header(HttpHeaders.LOCATION))
        .isEqualTo(publicUrl(contract.path("user", TestUsers.CAMILLE_ID)));
    assertThat(browser.code()).isEqualTo(303);
    assertThat(browser.header(HttpHeaders.LOCATION))
        .isEqualTo(loginWithRefMe(publicUrl(contract.path("login"))));
  }

  private static String publicUrl(String path) {
    return UriComponentsBuilder.newInstance()
        .scheme("https")
        .host("dons.example")
        .path(path)
        .toUriString();
  }

  // The server writes the slash of the target percent-encoded.
  private String loginWithRefMe(String loginUrl) {
    return UriComponentsBuilder.fromUriString(loginUrl)
        .queryParam("ref", URLEncoder.encode(me(), StandardCharsets.UTF_8))
        .build(true)
        .toUriString();
  }

  private String me() {
    return contract.path("me");
  }
}
