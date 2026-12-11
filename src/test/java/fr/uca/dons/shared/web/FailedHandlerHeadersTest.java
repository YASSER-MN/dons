package fr.uca.dons.shared.web;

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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * An error answer describes no representation of the failed handler: a cache or a client that kept
 * its validators, links or location would join them to the error.
 */
@Import(FailingController.class)
class FailedHandlerHeadersTest extends FunctionalTest {

  private static final List<String> REPRESENTATION_HEADERS =
      List.of(
          HttpHeaders.ETAG,
          HttpHeaders.LAST_MODIFIED,
          HttpHeaders.LINK,
          HttpHeaders.CONTENT_LOCATION);

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"H-13", "H-07"})
  void returnsNoHeaderOfTheFailedHandlerOn500(String accept) {
    MediaType format =
        BROWSER_ACCEPT.equals(accept) ? MediaType.TEXT_HTML : MediaType.APPLICATION_PROBLEM_JSON;

    Http.Response response =
        http.get(
            contract.local(FailingController.PATH),
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.COOKIE,
            Http.AUTH_COOKIE + "=not-a-valid-token");

    assertThat(response.code()).isEqualTo(500);
    assertThat(response.contentType().equalsTypeAndSubtype(format)).isTrue();
    for (String handlerHeader : REPRESENTATION_HEADERS) {
      assertThat(response.headerValues(handlerHeader)).as(handlerHeader).isEmpty();
    }
    assertThat(response.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(response.headerValues(HttpHeaders.CONTENT_LANGUAGE)).containsExactly("fr");
    assertThat(response.headerValues(HttpHeaders.VARY)).containsExactly(Http.VARY);
    // A server removes a cookie with an expiry date in the past (RFC 6265, section 3.1).
    assertThat(response.headerValues(HttpHeaders.SET_COOKIE))
        .singleElement()
        .asString()
        .startsWith(Http.AUTH_COOKIE + "=;")
        .contains("Expires=Thu, 01 Jan 1970");
  }

  /** The redirect has no body, so no language either. */
  @Test
  @Req({"H-12", "H-07"})
  void returnsNoHeaderOfTheFailedHandlerOnTheRedirectToTheLoginPage() {
    String refusing = contract.local(FailingController.REFUSING_PATH);

    Http.Response response = http.get(refusing, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(response.code()).isEqualTo(303);
    // The server writes the slash of the target percent-encoded.
    assertThat(response.header(HttpHeaders.LOCATION))
        .isEqualTo(
            UriComponentsBuilder.fromUriString(http.url(contract.path("login")))
                .queryParam("ref", URLEncoder.encode(refusing, StandardCharsets.UTF_8))
                .build(true)
                .toUriString());
    for (String handlerHeader : REPRESENTATION_HEADERS) {
      assertThat(response.headerValues(handlerHeader)).as(handlerHeader).isEmpty();
    }
    assertThat(response.headerValues(HttpHeaders.CONTENT_LANGUAGE)).isEmpty();
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(response.headerValues(HttpHeaders.VARY)).containsExactly(Http.VARY);
    assertThat(response.body()).isEmpty();
  }

  @Test
  @Req({"H-13", "H-07"})
  void returnsNoHeaderOfTheFailedHandlerOn401() {
    Http.Response response =
        http.get(
            contract.local(FailingController.REFUSING_PATH),
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE);

    assertThat(response.code()).isEqualTo(401);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    for (String handlerHeader : REPRESENTATION_HEADERS) {
      assertThat(response.headerValues(handlerHeader)).as(handlerHeader).isEmpty();
    }
    assertThat(response.headerValues(HttpHeaders.LOCATION)).isEmpty();
    // RFC 7617, section 2.1.
    assertThat(response.headerValues(HttpHeaders.WWW_AUTHENTICATE))
        .containsExactly("Basic realm=\"dons\", charset=\"UTF-8\"");
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(response.headerValues(HttpHeaders.CONTENT_LANGUAGE)).containsExactly("fr");
    assertThat(response.headerValues(HttpHeaders.VARY)).containsExactly(Http.VARY);
    assertThat(JsonPath.<Integer>read(response.body(), "$.status")).isEqualTo(401);
  }

  /** The 403 leaves the handler through the error dispatch of the server, as the 401 does. */
  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"H-13", "H-07"})
  void returnsNoHeaderOfTheFailedHandlerOn403(String accept) {
    Http.Response response =
        http.get(
            contract.local(FailingController.REFUSING_PATH),
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(response.code()).isEqualTo(403);
    for (String handlerHeader : REPRESENTATION_HEADERS) {
      assertThat(response.headerValues(handlerHeader)).as(handlerHeader).isEmpty();
    }
    assertThat(response.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(response.headerValues(HttpHeaders.WWW_AUTHENTICATE)).isEmpty();
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(response.headerValues(HttpHeaders.CONTENT_LANGUAGE)).containsExactly("fr");
    assertThat(response.headerValues(HttpHeaders.VARY)).containsExactly(Http.VARY);
    if (BROWSER_ACCEPT.equals(accept)) {
      assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
      assertThat(response.body()).contains("<html lang=\"fr\">", "<h1>Interdit</h1>");
    } else {
      assertThat(response.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
          .isTrue();
      assertThat(JsonPath.<Integer>read(response.body(), "$.status")).isEqualTo(403);
    }
  }
}
