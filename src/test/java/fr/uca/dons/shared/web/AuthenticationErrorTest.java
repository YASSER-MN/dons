package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestUsers;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

@Import(SecurityFailureSource.class)
class AuthenticationErrorTest extends FunctionalTest {

  @Test
  @Req({"H-12", "H-13"})
  void returns401WithWwwAuthenticateWhenBasicCredentialsAreWrongOnAPublicResource() {
    String wrong = TestUsers.CAMILLE.basic("not-the-password");

    Http.Response api = http.get(contract.path("root"), HttpHeaders.AUTHORIZATION, wrong);
    Http.Response browser =
        http.get(
            contract.path("root"),
            HttpHeaders.AUTHORIZATION,
            wrong,
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT);

    for (Http.Response response : List.of(api, browser)) {
      assertThat(response.code()).isEqualTo(401);
      assertThat(response.header(HttpHeaders.WWW_AUTHENTICATE))
          .isEqualTo("Basic realm=\"dons\", charset=\"UTF-8\"");
      assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
      assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
      assertThat(response.headerValues(HttpHeaders.SET_COOKIE)).isEmpty();
    }
    assertThat(api.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON)).isTrue();
    assertThat(JsonPath.<Integer>read(api.body(), "$.status")).isEqualTo(401);
    assertThat(JsonPath.<String>read(api.body(), "$.title")).isEqualTo("Authentification requise");
    assertThat(browser.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(browser.body())
        .contains("<html lang=\"fr\">", "<h1>Authentification requise</h1>")
        .doesNotContain("<script");
  }

  @Test
  @Req({"H-12", "H-13", "T-10"})
  void returns401InEnglishWithWwwAuthenticateWhenAcceptLanguageIsEnglish() {
    String wrong = TestUsers.CAMILLE.basic("not-the-password");

    Http.Response api =
        http.get(
            contract.path("root"),
            HttpHeaders.AUTHORIZATION,
            wrong,
            HttpHeaders.ACCEPT_LANGUAGE,
            "en");
    Http.Response browser =
        http.get(
            contract.path("root"),
            HttpHeaders.AUTHORIZATION,
            wrong,
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.ACCEPT_LANGUAGE,
            "en");

    for (Http.Response response : List.of(api, browser)) {
      assertThat(response.code()).isEqualTo(401);
      assertThat(response.header(HttpHeaders.WWW_AUTHENTICATE))
          .isEqualTo("Basic realm=\"dons\", charset=\"UTF-8\"");
      assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
      assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("en");
    }
    assertThat(api.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON)).isTrue();
    assertThat(JsonPath.<String>read(api.body(), "$.title")).isEqualTo("Unauthorized");
    assertThat(browser.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(browser.body()).contains("<html lang=\"en\">", "<h1>Unauthorized</h1>");
  }

  @ParameterizedTest(name = "{0}")
  @CsvSource({"fr, Interdit", "en, Forbidden"})
  @Req({"S-02", "H-13"})
  void returns403AsProblemJsonAndAsHtmlWhenTheCsrfTokenIsMissing(String language, String title) {
    Http.Response api =
        http.send(
            HttpMethod.POST,
            contract.path("root"),
            "a=b",
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT_LANGUAGE,
            language);
    Http.Response browser =
        http.send(
            HttpMethod.POST,
            contract.path("root"),
            "a=b",
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.ACCEPT_LANGUAGE,
            language);

    for (Http.Response response : List.of(api, browser)) {
      assertThat(response.code()).isEqualTo(403);
      assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
      assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo(language);
      assertThat(response.headerValues(HttpHeaders.WWW_AUTHENTICATE)).isEmpty();
    }
    assertThat(api.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON)).isTrue();
    assertThat(JsonPath.<Integer>read(api.body(), "$.status")).isEqualTo(403);
    assertThat(JsonPath.<String>read(api.body(), "$.title")).isEqualTo(title);
    assertThat(browser.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(browser.body())
        .contains("<html lang=\"" + language + "\">", "<h1>" + title + "</h1>")
        .doesNotContain("<script");
  }

  @Test
  @Req({"H-12", "H-13"})
  void returns403WhenAHandlerRefusesAnAuthenticatedUser() {
    String refused = contract.local(SecurityFailureSource.REFUSED);
    String camille = TestUsers.CAMILLE.basic();

    Http.Response api = http.get(refused, HttpHeaders.AUTHORIZATION, camille);
    Http.Response browser =
        http.get(refused, HttpHeaders.AUTHORIZATION, camille, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    for (Http.Response response : List.of(api, browser)) {
      assertThat(response.code()).isEqualTo(403);
      assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
      assertThat(response.headerValues(HttpHeaders.WWW_AUTHENTICATE)).isEmpty();
      assertThat(response.body()).doesNotContain(FailingController.SECRET);
    }
    assertThat(api.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON)).isTrue();
    assertThat(JsonPath.<String>read(api.body(), "$.title")).isEqualTo("Interdit");
    assertThat(browser.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(browser.body()).contains("<h1>Interdit</h1>");
  }

  @Test
  @Req({"H-12", "H-13"})
  void returns401WhenAHandlerThrowsASecurityExceptionForARequestWithNoCredentials() {
    Http.Response anonymous = http.get(contract.local(SecurityFailureSource.REFUSED));
    Http.Response unauthenticated = http.get(contract.local(SecurityFailureSource.UNAUTHENTICATED));

    for (Http.Response response : List.of(anonymous, unauthenticated)) {
      assertThat(response.code()).isEqualTo(401);
      assertThat(response.header(HttpHeaders.WWW_AUTHENTICATE))
          .isEqualTo("Basic realm=\"dons\", charset=\"UTF-8\"");
      assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
      assertThat(JsonPath.<String>read(response.body(), "$.title"))
          .isEqualTo("Authentification requise");
      assertThat(response.body()).doesNotContain(FailingController.SECRET);
    }
  }

  // The cookie format of the token-based services: Base64 of name, expiry, algorithm, signature.
  static Stream<Arguments> invalidAuthCookies() {
    String forgedSignature = "0".repeat(64);
    return Stream.of(
        Arguments.of("dummy value", "not-a-valid-token"),
        Arguments.of(
            "forged signature",
            encoded(TestUsers.CAMILLE.username() + ":4102444800000:SHA256:" + forgedSignature)),
        Arguments.of(
            "expired", encoded(TestUsers.CAMILLE.username() + ":1000:SHA256:" + forgedSignature)));
  }

  private static String encoded(String token) {
    return Base64.getEncoder()
        .withoutPadding()
        .encodeToString(token.getBytes(StandardCharsets.UTF_8));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("invalidAuthCookies")
  @Req({"S-08", "H-10", "H-13"})
  void clearsAnInvalidAuthCookieAndStaysPrivate(String name, String value) {
    String cookie = Http.AUTH_COOKIE + "=" + value;

    Http.Response page = http.get(contract.path("root"), HttpHeaders.COOKIE, cookie);
    Http.Response unauthorized =
        http.get(
            contract.path("root"),
            HttpHeaders.COOKIE,
            cookie,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic("not-the-password"));
    Http.Response forbidden =
        http.send(HttpMethod.DELETE, contract.path("root"), null, HttpHeaders.COOKIE, cookie);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("private, no-store");
    assertThat(unauthorized.code()).isEqualTo(401);
    assertThat(unauthorized.header(HttpHeaders.WWW_AUTHENTICATE))
        .isEqualTo("Basic realm=\"dons\", charset=\"UTF-8\"");
    assertThat(unauthorized.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(forbidden.code()).isEqualTo(403);
    assertThat(forbidden.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    // A server removes a cookie with an expiry date in the past (RFC 6265, section 3.1).
    for (Http.Response response : List.of(page, unauthorized, forbidden)) {
      assertThat(response.headerValues(HttpHeaders.SET_COOKIE))
          .filteredOn(setCookie -> setCookie.startsWith(Http.AUTH_COOKIE + "="))
          .singleElement()
          .asString()
          .startsWith(Http.AUTH_COOKIE + "=;")
          .contains("Expires=Thu, 01 Jan 1970");
    }
    assertThat(page.headerValues(HttpHeaders.SET_COOKIE)).hasSize(1);
    assertThat(unauthorized.headerValues(HttpHeaders.SET_COOKIE)).hasSize(1);
  }

  @Test
  @Req("H-12")
  void acceptsABasicPasswordWithNonAsciiCharacters() {
    Http.Response api =
        http.get(contract.path("root"), HttpHeaders.AUTHORIZATION, TestUsers.DOMINIQUE.basic());

    assertThat(api.code()).isEqualTo(200);
    assertThat(api.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("private, no-store");
    assertThat(api.headerValues(HttpHeaders.WWW_AUTHENTICATE)).isEmpty();
    assertThat(JsonPath.<String>read(api.body(), "$._links.self.href"))
        .isEqualTo(http.url(contract.path("root")));
  }
}
