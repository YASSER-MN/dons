package fr.uca.dons.listing.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import com.jayway.jsonpath.JsonPath;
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

class ListingWriteRefusalTest extends FunctionalTest {

  /**
   * The fixture values of the guarded listing: a PUT of them leaves its representation as it was.
   */
  private static final String GUARDED_STATE =
      """
      {"title": "Bureau en chêne",
       "description": "Un bureau en chêne à trois tiroirs.",
       "condition": "good", "zone": "15", "delivery": "shipping", "keywords": [],
       "given": false}
      """;

  /** The three writes of a listing, each with a body that changes the guarded listing. */
  enum Write {
    PUT(
        HttpMethod.PUT,
        MediaType.APPLICATION_JSON_VALUE,
        """
        {"title": "Bureau, remplacement refusé",
         "description": "Un bureau en chêne à trois tiroirs.",
         "condition": "good", "zone": "15", "delivery": "shipping", "keywords": [],
         "given": false}
        """),
    PATCH(
        HttpMethod.PATCH,
        "application/merge-patch+json",
        "{\"title\": \"Bureau, correctif refusé\"}"),
    DELETE(HttpMethod.DELETE, null, null);

    private final HttpMethod method;
    private final String contentType;
    private final String body;

    Write(HttpMethod method, String contentType, String body) {
      this.method = method;
      this.contentType = contentType;
      this.body = body;
    }
  }

  static Stream<Arguments> writesInBothFormats() {
    return Stream.of(Write.values())
        .flatMap(write ->
            Stream.of(MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT)
                .map(accept -> arguments(write, accept)));
  }

  @ParameterizedTest(name = "{0} {1}")
  @MethodSource("writesInBothFormats")
  @Req({"H-12", "H-13"})
  void returns401WhenNoCredentialsAreSent(Write write, String accept) {
    String before = guardedState();

    Http.Response refused = send(write, guarded(), accept, HttpHeaders.IF_MATCH, "*");

    assertRefused(refused, accept, 401, "Authentification requise");
    assertThat(refused.header(HttpHeaders.WWW_AUTHENTICATE)).startsWith("Basic ");
    assertThat(guardedState()).isEqualTo(before);
  }

  @ParameterizedTest(name = "{0} {1}")
  @MethodSource("writesInBothFormats")
  @Req({"S-05", "H-13"})
  void returns403WhenTheUserIsNotTheDonor(Write write, String accept) {
    String before = guardedState();

    Http.Response refused =
        send(
            write,
            guarded(),
            accept,
            HttpHeaders.IF_MATCH,
            "*",
            HttpHeaders.AUTHORIZATION,
            TestUsers.DOMINIQUE.basic());

    assertRefused(refused, accept, 403, "Interdit");
    assertThat(refused.headerValues(HttpHeaders.WWW_AUTHENTICATE)).isEmpty();
    assertThat(guardedState()).isEqualTo(before);
  }

  @ParameterizedTest(name = "{0} {1}")
  @MethodSource("writesInBothFormats")
  @Req({"H-11", "H-13"})
  void returns404WhenNoListingHasTheId(Write write, String accept) {
    String path = contract.path("listing", TestListings.NO_SUCH_ID);

    Http.Response refused =
        send(
            write,
            path,
            accept,
            HttpHeaders.IF_MATCH,
            "*",
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertRefused(refused, accept, 404, "Non trouvé");
    Http.Response read = http.get(path, HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
    assertThat(read.code()).isEqualTo(404);
  }

  @ParameterizedTest(name = "{0} {1}")
  @MethodSource("writesInBothFormats")
  @Req({"H-11", "H-13"})
  void returns410WhenTheListingIsDeleted(Write write, String accept) {
    String path = contract.path("listing", TestListings.DELETED_ID);

    Http.Response refused =
        send(
            write,
            path,
            accept,
            HttpHeaders.IF_MATCH,
            "*",
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertRefused(refused, accept, 410, "Ressource supprimée");
    Http.Response read = http.get(path, HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
    assertThat(read.code()).isEqualTo(410);
  }

  @ParameterizedTest(name = "{0} {1}")
  @MethodSource("writesInBothFormats")
  @Req({"H-09", "H-13"})
  void returns428WhenNoPreconditionIsSent(Write write, String accept) {
    String before = guardedState();

    Http.Response refused =
        send(write, guarded(), accept, HttpHeaders.AUTHORIZATION, TestUsers.CAMILLE.basic());

    assertRefused(refused, accept, 428, "Précondition requise");
    assertThat(guardedState()).isEqualTo(before);
  }

  @ParameterizedTest(name = "{0} {1}")
  @MethodSource("writesInBothFormats")
  @Req({"H-09", "H-13"})
  void returns412WhenIfMatchIsStale(Write write, String accept) {
    String stale = currentTag();
    Http.Response edit =
        http.send(
            HttpMethod.PUT,
            guarded(),
            GUARDED_STATE,
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.IF_MATCH,
            "*",
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());
    assertThat(edit.code()).isEqualTo(200);
    String before = guardedState();

    Http.Response refused =
        send(
            write,
            guarded(),
            accept,
            HttpHeaders.IF_MATCH,
            stale,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertRefused(refused, accept, 412, "Précondition échouée");
    assertThat(guardedState()).isEqualTo(before);
  }

  /** RFC 9110, section 13.1.1: If-Match uses the strong comparison, a weak tag never matches. */
  @ParameterizedTest(name = "{0} {1}")
  @MethodSource("writesInBothFormats")
  @Req({"H-09", "H-13"})
  void returns412WhenIfMatchIsWeak(Write write, String accept) {
    String before = guardedState();

    Http.Response refused =
        send(
            write,
            guarded(),
            accept,
            HttpHeaders.IF_MATCH,
            "W/" + currentTag(),
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertRefused(refused, accept, 412, "Précondition échouée");
    assertThat(guardedState()).isEqualTo(before);
  }

  @ParameterizedTest(name = "{0} {1}")
  @MethodSource("writesInBothFormats")
  @Req({"H-09", "H-13"})
  void returns412WhenIfUnmodifiedSinceIsOlder(Write write, String accept) {
    String before = guardedState();

    Http.Response refused =
        send(
            write,
            guarded(),
            accept,
            HttpHeaders.IF_UNMODIFIED_SINCE,
            "Fri, 01 May 2026 09:00:00 GMT",
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertRefused(refused, accept, 412, "Précondition échouée");
    assertThat(guardedState()).isEqualTo(before);
  }

  /** RFC 9110, section 13.1.4: a value that is not a valid date is ignored. */
  @ParameterizedTest(name = "{0} {1}")
  @MethodSource("writesInBothFormats")
  @Req({"H-09", "H-13"})
  void returns428WhenIfUnmodifiedSinceIsNotADate(Write write, String accept) {
    String before = guardedState();

    Http.Response refused =
        send(
            write,
            guarded(),
            accept,
            HttpHeaders.IF_UNMODIFIED_SINCE,
            "yesterday",
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertRefused(refused, accept, 428, "Précondition requise");
    assertThat(guardedState()).isEqualTo(before);
  }

  @ParameterizedTest(name = "{0} {1}")
  @MethodSource("writesInBothFormats")
  @Req({"H-09", "H-13"})
  void returns412WhenIfNoneMatchIsAWildcard(Write write, String accept) {
    String before = guardedState();

    Http.Response refused =
        send(
            write,
            guarded(),
            accept,
            HttpHeaders.IF_NONE_MATCH,
            "*",
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertRefused(refused, accept, 412, "Précondition échouée");
    assertThat(guardedState()).isEqualTo(before);
  }

  /** RFC 9110, section 13.1.2: If-None-Match uses the weak comparison. */
  @ParameterizedTest(name = "{0} {1}")
  @MethodSource("writesInBothFormats")
  @Req({"H-09", "H-13"})
  void returns412WhenIfNoneMatchHoldsTheCurrentTag(Write write, String accept) {
    String before = guardedState();

    Http.Response refused =
        send(
            write,
            guarded(),
            accept,
            HttpHeaders.IF_NONE_MATCH,
            "W/" + currentTag(),
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertRefused(refused, accept, 412, "Précondition échouée");
    assertThat(guardedState()).isEqualTo(before);
  }

  /** If-None-Match alone cannot prevent a lost update (RFC 6585, section 3). */
  @ParameterizedTest(name = "{0} {1}")
  @MethodSource("writesInBothFormats")
  @Req({"H-09", "H-13"})
  void returns428WhenIfNoneMatchHoldsAnotherTagAndNoIfMatchIsSent(Write write, String accept) {
    String before = guardedState();

    Http.Response refused =
        send(
            write,
            guarded(),
            accept,
            HttpHeaders.IF_NONE_MATCH,
            "\"999-0123456789abcdef01234567\"",
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertRefused(refused, accept, 428, "Précondition requise");
    assertThat(guardedState()).isEqualTo(before);
  }

  static Stream<Arguments> invalidEditsInBothFormats() {
    String blankTitle =
        """
        {"title": "  ",
         "description": "Un bureau en chêne à trois tiroirs.",
         "condition": "good", "zone": "15", "delivery": "shipping", "keywords": [],
         "given": false}
        """;
    return Stream.of(MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT)
        .flatMap(accept ->
            Stream.of(
                arguments(HttpMethod.PUT, MediaType.APPLICATION_JSON_VALUE, blankTitle, accept),
                arguments(
                    HttpMethod.PATCH,
                    "application/merge-patch+json",
                    "{\"title\": \"  \"}",
                    accept)));
  }

  /** RFC 9110, section 13.2.1: the preconditions are evaluated before the content is processed. */
  @ParameterizedTest(name = "{0} {3}")
  @MethodSource("invalidEditsInBothFormats")
  @Req({"H-09", "H-13"})
  void returns412BeforeThe422WhenIfMatchIsStaleAndTheBodyIsInvalid(
      HttpMethod method, String contentType, String body, String accept) {
    String before = guardedState();

    Http.Response refused =
        http.send(
            method,
            guarded(),
            body,
            HttpHeaders.CONTENT_TYPE,
            contentType,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.IF_MATCH,
            "\"999-0123456789abcdef01234567\"",
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertRefused(refused, accept, 412, "Précondition échouée");
    assertThat(guardedState()).isEqualTo(before);
  }

  private Http.Response send(Write write, String path, String accept, String... headers) {
    List<String> all = new ArrayList<>(List.of(HttpHeaders.ACCEPT, accept));
    if (write.contentType != null) {
      all.add(HttpHeaders.CONTENT_TYPE);
      all.add(write.contentType);
    }
    all.addAll(List.of(headers));
    return http.send(write.method, path, write.body, all.toArray(String[]::new));
  }

  static void assertRefused(Http.Response refused, String accept, int status, String title) {
    assertThat(refused.code()).isEqualTo(status);
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(refused.headerValues(HttpHeaders.CONTENT_LOCATION)).isEmpty();
    if (BROWSER_ACCEPT.equals(accept)) {
      assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
      assertThat(refused.body()).contains("<h1>" + title + "</h1>");
    } else {
      assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
          .isTrue();
      assertThat(JsonPath.<Integer>read(refused.body(), "$.status")).isEqualTo(status);
      assertThat(JsonPath.<String>read(refused.body(), "$.title")).isEqualTo(title);
    }
  }

  private String guardedState() {
    Http.Response read = http.get(guarded(), HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
    assertThat(read.code()).isEqualTo(200);
    return read.body();
  }

  private String currentTag() {
    Http.Response read = http.get(guarded(), HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
    assertThat(read.code()).isEqualTo(200);
    return read.header(HttpHeaders.ETAG);
  }

  private String guarded() {
    return contract.path("listing", TestListings.GUARDED_ID);
  }
}
