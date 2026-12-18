package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Alternates;
import fr.uca.dons.support.EntityTags;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.Stylesheet;
import fr.uca.dons.support.TestUsers;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class StyleTest extends FunctionalTest {

  private static final String CSS = "text/css;charset=UTF-8";

  /** What a browser sends for a stylesheet link. */
  private static final String STYLESHEET_ACCEPT = "text/css,*/*;q=0.1";

  @Test
  @Req("H-07")
  void returnsTheStylesheetWithAStrongTag() throws IOException {
    Http.Response response = http.get(style(), HttpHeaders.ACCEPT, STYLESHEET_ACCEPT);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.headerValues(HttpHeaders.CONTENT_TYPE)).containsExactly(CSS);
    assertThat(response.header(HttpHeaders.ETAG)).matches(EntityTags.STRONG);
    assertThat(response.headerValues(HttpHeaders.VARY)).containsExactly(Http.VARY);
    assertThat(response.headerValues(HttpHeaders.CONTENT_LANGUAGE)).containsExactly("fr");
    assertThat(response.body())
        .isEqualTo(Files.readString(Stylesheet.FILE, StandardCharsets.UTF_8));
  }

  /** RFC 9110, section 15.4.5: the headers that a 304 repeats from the 200. */
  @Test
  @Req("H-08")
  void returns304WithTheHeadersOfThe200WhenTagIsCurrent() {
    Http.Response first = http.get(style(), HttpHeaders.ACCEPT, STYLESHEET_ACCEPT);
    String tag = first.header(HttpHeaders.ETAG);

    Http.Response second =
        http.get(style(), HttpHeaders.ACCEPT, STYLESHEET_ACCEPT, HttpHeaders.IF_NONE_MATCH, tag);

    assertThat(first.code()).isEqualTo(200);
    assertThat(second.code()).isEqualTo(304);
    assertThat(second.body()).isEmpty();
    assertThat(second.header(HttpHeaders.ETAG)).isEqualTo(tag);
    for (String name :
        List.of(HttpHeaders.CACHE_CONTROL, HttpHeaders.CONTENT_LANGUAGE, HttpHeaders.VARY)) {
      assertThat(second.header(name)).as(name).isNotNull().isEqualTo(first.header(name));
    }
  }

  @Test
  void returns200WhenTagIsOld() {
    Http.Response response =
        http.get(
            style(),
            HttpHeaders.ACCEPT,
            STYLESHEET_ACCEPT,
            HttpHeaders.IF_NONE_MATCH,
            "\"another-build\"");

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.ETAG)).isNotEqualTo("\"another-build\"");
    assertThat(response.body()).contains("@layer reset, tokens, base");
  }

  @Test
  void returnsTheSameHeadersAndNoBodyForHead() {
    Http.Response get = http.get(style(), HttpHeaders.ACCEPT, STYLESHEET_ACCEPT);
    Http.Response head = http.head(style(), HttpHeaders.ACCEPT, STYLESHEET_ACCEPT);

    assertThat(head.code()).isEqualTo(200);
    assertThat(head.body()).isEmpty();
    for (String name :
        List.of(
            HttpHeaders.CONTENT_TYPE,
            HttpHeaders.ETAG,
            HttpHeaders.CACHE_CONTROL,
            HttpHeaders.CONTENT_LANGUAGE,
            HttpHeaders.VARY)) {
      assertThat(head.header(name)).as(name).isNotNull().isEqualTo(get.header(name));
    }
  }

  @Test
  @Req("H-07")
  void returnsNoCacheForAnAnonymousRequest() {
    Http.Response response = http.get(style(), HttpHeaders.ACCEPT, STYLESHEET_ACCEPT);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-cache");
    assertThat(response.body()).isNotEmpty();
  }

  /** A browser sends the cookie with the request for the stylesheet. */
  @Test
  @Req("H-10")
  void returnsPrivateNoCacheForAnAuthenticatedRequest() {
    String cookie = TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE));

    Http.Response response =
        http.get(style(), HttpHeaders.ACCEPT, STYLESHEET_ACCEPT, HttpHeaders.COOKIE, cookie);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("private, no-cache");
    assertThat(response.body()).isNotEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"text/css", "*/*", STYLESHEET_ACCEPT})
  void returnsTheStylesheetForAnAcceptThatMatches(String accept) {
    Http.Response response = http.get(style(), HttpHeaders.ACCEPT, accept);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.headerValues(HttpHeaders.CONTENT_TYPE)).containsExactly(CSS);
    assertThat(response.body()).isNotEmpty();
  }

  @ParameterizedTest
  @CsvSource({
    "application/json, application/problem+json, '\"status\":406'",
    "text/html, text/html, <p>Erreur 406</p>"
  })
  @Req("H-05")
  void returns406WithTheAlternateWhenNoTypeMatches(
      String accept, String errorType, String errorText) {
    Http.Response response = http.get(style(), HttpHeaders.ACCEPT, accept);

    assertThat(response.code()).isEqualTo(406);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.parseMediaType(errorType)))
        .as("%s is %s", response.contentType(), errorType)
        .isTrue();
    Alternates.assertTheAlternates(
        http.url(style()), response.headerValues(HttpHeaders.LINK), List.of(CSS));
    assertThat(response.body()).contains(errorText);
  }

  private String style() {
    return contract.path("style");
  }
}
