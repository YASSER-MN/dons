package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestUsers;
import java.util.Collections;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

class RootCsrfTest extends FunctionalTest {

  @Test
  @Req("S-02")
  void returns403WhenAFormPostCarriesNoToken() {
    Http.Response response =
        http.send(
            HttpMethod.POST,
            contract.path("root"),
            "a=b",
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE);

    assertThat(response.code()).isEqualTo(403);
  }

  @Test
  @Req("S-02")
  void returns403WhenAFormPostWithACharsetParameterCarriesNoToken() {
    Http.Response response =
        http.send(
            HttpMethod.POST,
            contract.path("root"),
            "a=b",
            HttpHeaders.CONTENT_TYPE,
            "application/x-www-form-urlencoded; charset=UTF-8");

    assertThat(response.code()).isEqualTo(403);
  }

  @Test
  @Req("S-02")
  void returns403WhenAFormPostWithNoTokenRepeatsTheWildcardInAccept() {
    Http.Response response =
        http.send(
            HttpMethod.POST,
            contract.path("root"),
            "a=b",
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            String.join(",", Collections.nCopies(40, "*/*")));

    assertThat(response.code()).isEqualTo(403);
  }

  @Test
  @Req("S-02")
  void returns403WhenADeleteWithTheAuthCookieCarriesNoToken() {
    Http.Response response =
        http.send(HttpMethod.DELETE, contract.path("root"), null, HttpHeaders.COOKIE, authCookie());

    assertThat(response.code()).isEqualTo(403);
    assertThat(response.headerValues(HttpHeaders.SET_COOKIE))
        .as("a valid cookie is not cleared")
        .noneMatch(cookie -> cookie.startsWith(Http.AUTH_COOKIE));
  }

  @Test
  @Req({"S-02", "H-10"})
  void returns200WithPrivateNoStoreWhenAGetCarriesTheAuthCookieAndNoToken() {
    Http.Response response = http.get(contract.path("root"), HttpHeaders.COOKIE, authCookie());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("private, no-store");
    assertThat(response.headerValues(HttpHeaders.SET_COOKIE)).isEmpty();
    assertThat(response.body()).contains("_links");
  }

  @Test
  @Req("S-02")
  void keepsTheCsrfTokenOfAnOpenFormWhenARequestCarriesTheAuthCookie() {
    String authCookie = authCookie();
    TestUsers.OpenForm open = TestUsers.openLoginForm(http, contract);

    Http.Response response =
        http.get(contract.path("root"), HttpHeaders.COOKIE, authCookie + "; " + open.cookie());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.headerValues(HttpHeaders.SET_COOKIE)).isEmpty();
  }

  private String authCookie() {
    return TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE));
  }
}
