package fr.uca.dons.listing.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestUsers;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

class ListingConditionalTest extends FunctionalTest {

  /** The `updated_at` of the bicycle fixture, as an HTTP date (RFC 9110, section 5.6.7). */
  private static final String BICYCLE_UPDATED_AT = "Wed, 04 Mar 2026 18:40:00 GMT";

  @ParameterizedTest
  @ValueSource(strings = {BROWSER_ACCEPT, "application/hal+json", "application/json"})
  @Req("H-08")
  void returns304WithEtagLastModifiedCacheControlAndVaryWhenTagIsCurrent(String accept) {
    Http.Response first = http.get(bicycle(), HttpHeaders.ACCEPT, accept);
    String tag = first.header(HttpHeaders.ETAG);

    Http.Response second =
        http.get(bicycle(), HttpHeaders.ACCEPT, accept, HttpHeaders.IF_NONE_MATCH, tag);

    assertThat(first.code()).isEqualTo(200);
    assertThat(tag.startsWith("W/")).isEqualTo(accept.equals(BROWSER_ACCEPT));
    assertThat(first.headerValues(HttpHeaders.LAST_MODIFIED)).containsExactly(BICYCLE_UPDATED_AT);
    assertThat(second.code()).isEqualTo(304);
    assertThat(second.body()).isEmpty();
    assertThat(second.headerValues(HttpHeaders.ETAG)).containsExactly(tag);
    assertThat(second.headerValues(HttpHeaders.LAST_MODIFIED)).containsExactly(BICYCLE_UPDATED_AT);
    assertThat(second.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("public, max-age=60, s-maxage=60");
    assertThat(second.headerValues(HttpHeaders.VARY)).containsExactly(Http.VARY);
    assertThat(second.headerValues(HttpHeaders.CONTENT_LANGUAGE))
        .isEqualTo(first.headerValues(HttpHeaders.CONTENT_LANGUAGE));
    assertThat(second.headerValues(HttpHeaders.LINK))
        .isEqualTo(first.headerValues(HttpHeaders.LINK));
  }

  @Test
  @Req("H-07")
  void returnsAnotherTagWhenTheMediaTypeChanges() {
    String hal =
        http.get(bicycle(), HttpHeaders.ACCEPT, MediaTypes.HAL_JSON_VALUE).header(HttpHeaders.ETAG);
    String json =
        http.get(bicycle(), HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
            .header(HttpHeaders.ETAG);

    assertThat(hal).isNotBlank();
    assertThat(json).isNotBlank().isNotEqualTo(hal);
  }

  @ParameterizedTest
  @ValueSource(strings = {BROWSER_ACCEPT, "application/hal+json"})
  @Req("H-07")
  void returnsAnotherTagWhenTheLanguageChanges(String accept) {
    String french = http.get(bicycle(), HttpHeaders.ACCEPT, accept).header(HttpHeaders.ETAG);
    String english =
        http.get(bicycle(), HttpHeaders.ACCEPT, accept, HttpHeaders.ACCEPT_LANGUAGE, "en")
            .header(HttpHeaders.ETAG);

    assertThat(french).isNotBlank();
    assertThat(english).isNotBlank().isNotEqualTo(french);
  }

  @ParameterizedTest
  @ValueSource(strings = {BROWSER_ACCEPT, "application/hal+json"})
  @Req("H-07")
  void returnsAnotherTagAfterAnEdit(String accept) {
    String before = http.get(edited(), HttpHeaders.ACCEPT, accept).header(HttpHeaders.ETAG);
    String current =
        http.get(edited(), HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
            .header(HttpHeaders.ETAG);

    Http.Response edit =
        http.send(
            HttpMethod.PUT,
            edited(),
            """
            {"title": "Chaise pliante", "description": "Une chaise pliante en bois.",
             "condition": "good", "zone": "63", "delivery": "hand", "keywords": ["chaise"],
             "given": false}
            """,
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.IF_MATCH,
            current,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());
    String after = http.get(edited(), HttpHeaders.ACCEPT, accept).header(HttpHeaders.ETAG);

    assertThat(edit.code()).isEqualTo(200);
    assertThat(before).isNotBlank();
    assertThat(after).isNotBlank().isNotEqualTo(before);
  }

  static Stream<Arguments> datesNotOlderThanLastModified() {
    return Stream.of(
        Arguments.of(BROWSER_ACCEPT, BICYCLE_UPDATED_AT),
        Arguments.of(BROWSER_ACCEPT, "Thu, 05 Mar 2026 09:00:00 GMT"),
        Arguments.of(MediaTypes.HAL_JSON_VALUE, BICYCLE_UPDATED_AT),
        Arguments.of(MediaTypes.HAL_JSON_VALUE, "Thu, 05 Mar 2026 09:00:00 GMT"));
  }

  @ParameterizedTest
  @MethodSource("datesNotOlderThanLastModified")
  @Req("H-08")
  void returns304WhenIfModifiedSinceIsNotOlderThanLastModified(String accept, String date) {
    Http.Response response =
        http.get(bicycle(), HttpHeaders.ACCEPT, accept, HttpHeaders.IF_MODIFIED_SINCE, date);

    assertThat(response.code()).isEqualTo(304);
    assertThat(response.body()).isEmpty();
    assertThat(response.headerValues(HttpHeaders.LAST_MODIFIED))
        .containsExactly(BICYCLE_UPDATED_AT);
    assertThat(response.headerValues(HttpHeaders.ETAG)).hasSize(1);
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("public, max-age=60, s-maxage=60");
  }

  @ParameterizedTest
  @ValueSource(strings = {BROWSER_ACCEPT, "application/hal+json"})
  @Req("H-08")
  void returns200WhenIfModifiedSinceIsOlderThanLastModified(String accept) {
    Http.Response response =
        http.get(
            bicycle(),
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.IF_MODIFIED_SINCE,
            "Wed, 04 Mar 2026 18:39:59 GMT");

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.headerValues(HttpHeaders.LAST_MODIFIED))
        .containsExactly(BICYCLE_UPDATED_AT);
    assertThat(response.body()).contains("Vélo de ville");
  }

  /** RFC 9110, section 13.1.3: a recipient ignores If-Modified-Since beside If-None-Match. */
  @ParameterizedTest
  @ValueSource(strings = {BROWSER_ACCEPT, "application/hal+json"})
  @Req("H-08")
  void ignoresIfModifiedSinceWhenIfNoneMatchIsPresent(String accept) {
    Http.Response response =
        http.get(
            bicycle(),
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.IF_NONE_MATCH,
            "\"0-another-tag\"",
            HttpHeaders.IF_MODIFIED_SINCE,
            BICYCLE_UPDATED_AT);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.headerValues(HttpHeaders.LAST_MODIFIED))
        .containsExactly(BICYCLE_UPDATED_AT);
    assertThat(response.body()).contains("Vélo de ville");
  }

  /** RFC 9110, section 13.1.3: a value that is not a valid HTTP-date is ignored. */
  @ParameterizedTest
  @ValueSource(strings = {BROWSER_ACCEPT, "application/hal+json"})
  @Req("H-08")
  void ignoresAnIfModifiedSinceThatIsNotADate(String accept) {
    Http.Response response =
        http.get(bicycle(), HttpHeaders.ACCEPT, accept, HttpHeaders.IF_MODIFIED_SINCE, "yesterday");

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.headerValues(HttpHeaders.LAST_MODIFIED))
        .containsExactly(BICYCLE_UPDATED_AT);
    assertThat(response.body()).contains("Vélo de ville");
  }

  private String bicycle() {
    return contract.path("listing", TestListings.BICYCLE_ID);
  }

  private String edited() {
    return contract.path("listing", TestListings.EDITED_ID);
  }
}
