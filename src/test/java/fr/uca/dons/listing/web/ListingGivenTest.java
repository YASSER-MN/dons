package fr.uca.dons.listing.web;

import static fr.uca.dons.support.Refusals.assertRefused;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestUsers;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

class ListingGivenTest extends FunctionalTest {

  /** The two edits of a listing, each with a body that changes the title of the given lamp. */
  enum Edit {
    PUT(
        HttpMethod.PUT,
        MediaType.APPLICATION_JSON_VALUE,
        """
        {"title": "Lampe, remplacement refusé",
         "description": "Une lampe de bureau articulée, ampoule fournie.",
         "condition": "very-good", "zone": "03", "delivery": "shipping", "keywords": [],
         "given": true}
        """),
    PATCH(
        HttpMethod.PATCH,
        "application/merge-patch+json",
        "{\"title\": \"Lampe, correctif refusé\"}");

    private final HttpMethod method;
    private final String contentType;
    private final String body;

    Edit(HttpMethod method, String contentType, String body) {
      this.method = method;
      this.contentType = contentType;
      this.body = body;
    }
  }

  enum Precondition {
    NONE,
    OLD_TAG,
    CURRENT_TAG
  }

  static Stream<Arguments> editsWithEachPreconditionInBothFormats() {
    return Stream.of(Edit.values())
        .flatMap(edit ->
            Stream.of(Precondition.values())
                .flatMap(precondition ->
                    Stream.of(MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT)
                        .map(accept -> arguments(edit, precondition, accept))));
  }

  /**
   * The given state does not depend on the content or on the preconditions, so the 409 comes before
   * them: RFC 9110, section 13.2.1, a failure found before the content is processed takes
   * precedence over the preconditions.
   */
  @ParameterizedTest(name = "{0} {1} {2}")
  @MethodSource("editsWithEachPreconditionInBothFormats")
  @Req({"F-13", "H-09", "H-13"})
  void returns409WhenTheListingIsGiven(Edit edit, Precondition precondition, String accept) {
    String path = contract.path("listing", TestListings.LAMP_ID);
    String before = state(path);
    List<String> headers =
        new ArrayList<>(
            List.of(
                HttpHeaders.ACCEPT,
                accept,
                HttpHeaders.CONTENT_TYPE,
                edit.contentType,
                HttpHeaders.AUTHORIZATION,
                TestUsers.CAMILLE.basic()));
    switch (precondition) {
      case NONE -> {}
      case OLD_TAG ->
          headers.addAll(List.of(HttpHeaders.IF_MATCH, "\"0-0123456789abcdef01234567\""));
      case CURRENT_TAG -> headers.addAll(List.of(HttpHeaders.IF_MATCH, currentTag(path)));
    }

    Http.Response refused = http.send(edit.method, path, edit.body, headers.toArray(String[]::new));

    assertRefused(refused, accept, 409, "Conflit");
    assertThat(state(path)).isEqualTo(before);
  }

  /** A given listing can be deleted, so its DELETE has no 409 step before the 428. */
  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"F-13", "H-09"})
  void returns428WhenADeleteOfAGivenListingHasNoPrecondition(String accept) {
    String path = contract.path("listing", TestListings.LAMP_ID);
    String before = state(path);

    Http.Response refused =
        http.send(
            HttpMethod.DELETE,
            path,
            null,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertRefused(refused, accept, 428, "Précondition requise");
    assertThat(state(path)).isEqualTo(before);
  }

  private String state(String path) {
    Http.Response read = http.get(path, HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
    assertThat(read.code()).isEqualTo(200);
    return read.body();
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
