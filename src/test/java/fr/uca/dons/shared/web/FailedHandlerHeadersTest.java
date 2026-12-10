package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

/**
 * An error answer describes no representation of the failed handler: a cache or a client that kept
 * its validators, links or location would join them to the error.
 */
@Import(FailingController.class)
class FailedHandlerHeadersTest extends FunctionalTest {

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
    for (String handlerHeader :
        List.of(
            HttpHeaders.ETAG,
            HttpHeaders.LAST_MODIFIED,
            HttpHeaders.LINK,
            HttpHeaders.CONTENT_LOCATION,
            HttpHeaders.LOCATION)) {
      assertThat(response.headerValues(handlerHeader)).as(handlerHeader).isEmpty();
    }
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
}
