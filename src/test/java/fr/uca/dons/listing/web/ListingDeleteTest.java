package fr.uca.dons.listing.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestUsers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

class ListingDeleteTest extends FunctionalTest {

  /**
   * RFC 9110, section 9.3.5: a 204 says that the action succeeded and that the answer has no
   * content. The row keeps a tombstone, so the URL answers 410, not 404 (H-11).
   */
  @Test
  @Req({"F-13", "H-11"})
  void returns204ThenGetReturns410() {
    String path = contract.path("listing", TestListings.TO_DELETE_ID);

    Http.Response response = delete(path, currentTag(path), MediaType.APPLICATION_JSON_VALUE);

    assertThat(response.code()).isEqualTo(204);
    assertThat(response.body()).isEmpty();
    assertThat(response.headerValues(HttpHeaders.CONTENT_TYPE)).isEmpty();
    assertThat(response.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(response.headerValues(HttpHeaders.LAST_MODIFIED)).isEmpty();
    assertThat(response.headerValues(HttpHeaders.CONTENT_LOCATION)).isEmpty();
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertGone(path);
  }

  /**
   * A repeated DELETE leaves the state that the first one left (H-01). RFC 9110, section 13.2.1:
   * the server ignores the preconditions when the answer without them would be neither 2xx nor 412,
   * so even {@code If-Match: *}, false for a resource with no current representation, gives 410.
   */
  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"H-11", "H-01", "H-13"})
  void returns410WhenTheListingIsAlreadyDeleted(String accept) {
    String path = contract.path("listing", TestListings.DELETED_ID);

    Http.Response response = delete(path, "*", accept);

    assertThat(response.code()).isEqualTo(410);
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(response.headerValues(HttpHeaders.ETAG)).isEmpty();
    if (BROWSER_ACCEPT.equals(accept)) {
      assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
      assertThat(response.body()).contains("<h1>Ressource supprimée</h1>");
    } else {
      assertThat(response.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
          .isTrue();
      assertThat(JsonPath.<Integer>read(response.body(), "$.status")).isEqualTo(410);
      assertThat(JsonPath.<String>read(response.body(), "$.title"))
          .isEqualTo("Ressource supprimée");
    }
    assertGone(path);
  }

  /** The given state, final for an edit, does not stop a deletion. */
  @Test
  @Req("F-13")
  void deletesAGivenListing() {
    String path = contract.path("listing", TestListings.GIVEN_TO_DELETE_ID);

    Http.Response response = delete(path, currentTag(path), MediaType.APPLICATION_JSON_VALUE);

    assertThat(response.code()).isEqualTo(204);
    assertThat(response.body()).isEmpty();
    assertThat(response.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertGone(path);
  }

  private Http.Response delete(String path, String ifMatch, String accept) {
    return http.send(
        HttpMethod.DELETE,
        path,
        null,
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.IF_MATCH,
        ifMatch,
        HttpHeaders.AUTHORIZATION,
        TestUsers.CAMILLE.basic());
  }

  private void assertGone(String path) {
    Http.Response api = http.get(path, HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
    Http.Response browser = http.get(path, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(api.code()).isEqualTo(410);
    assertThat(api.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON)).isTrue();
    assertThat(browser.code()).isEqualTo(410);
    assertThat(browser.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
  }

  private String currentTag(String path) {
    Http.Response read =
        http.get(
            path,
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());
    assertThat(read.code()).isEqualTo(200);
    return read.header(HttpHeaders.ETAG);
  }
}
