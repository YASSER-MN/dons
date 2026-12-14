package fr.uca.dons.search.web;

import static fr.uca.dons.support.Refusals.assertRefused;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestSearches;
import fr.uca.dons.support.TestUsers;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponentsBuilder;

/** The refusals of a write to one saved search. Each test works on a search that it creates. */
class SearchWriteRefusalTest extends FunctionalTest {

  /** RFC 7396, section 4: the media type of a merge patch document. */
  private static final String MERGE_PATCH = "application/merge-patch+json";

  private static final String LAMP_SEARCH =
      """
      {"text": "Lampe", "zone": "63", "keywords": ["lampe", "bureau"], "notify": true}
      """;

  /** A search that a test created, deleted after the test by its owner. */
  private record Created(TestUsers.Account owner, String path) {}

  private final List<Created> created = new ArrayList<>();

  @AfterEach
  void deleteCreatedSearches() {
    created.forEach(search -> TestSearches.delete(http, search.owner(), search.path()));
  }

  /**
   * Each patch changes one filter of the search: a value, the order of the keywords (the order is
   * stored), or the removal of a filter (RFC 7396, section 2: null removes a member).
   */
  static Stream<Arguments> changedFilters() {
    return Stream.of(
            arguments("{\"text\": \"Lampe de bureau\"}", "#/text"),
            arguments("{\"zone\": \"03\"}", "#/zone"),
            arguments("{\"condition\": \"good\"}", "#/condition"),
            arguments("{\"delivery\": \"hand\"}", "#/delivery"),
            arguments("{\"keywords\": [\"bureau\", \"lampe\"]}", "#/keywords"),
            arguments("{\"zone\": null}", "#/zone"))
        .flatMap(changed ->
            Stream.of(MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT)
                .map(accept -> arguments(changed.get()[0], changed.get()[1], accept)));
  }

  @ParameterizedTest(name = "{0}, {2}")
  @MethodSource("changedFilters")
  @Req("H-13")
  void returns422WhenPatchChangesFilter(String patch, String pointer, String accept) {
    TestUsers.Registered owner = TestUsers.register(http, contract, "fixedfilter");
    String path = createSearch(owner);
    String tagBefore = read(owner, path).header(HttpHeaders.ETAG);

    Http.Response refused = patch(owner, path, patch, accept, tagBefore);

    assertThat(refused.code()).isEqualTo(422);
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.CONTENT_LOCATION)).isEmpty();
    assertThat(refused.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(refused.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    if (BROWSER_ACCEPT.equals(accept)) {
      assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
      assertThat(refused.body()).contains("<h1>Contenu non traitable</h1>");
    } else {
      assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
          .isTrue();
      assertThat(JsonPath.<Integer>read(refused.body(), "$.status")).isEqualTo(422);
      assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].pointer"))
          .containsExactly(pointer);
      assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].detail"))
          .containsExactly("Ce filtre est fixé à la création de la recherche.");
    }
    assertThat(read(owner, path).header(HttpHeaders.ETAG)).isEqualTo(tagBefore);
  }

  /** RFC 7396, section 2: null removes the member, and a search needs its switch. */
  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("H-13")
  void returns422WhenNotifyIsNull(String accept) {
    TestUsers.Registered owner = TestUsers.register(http, contract, "nullnotify");
    String path = createSearch(owner);
    String tagBefore = read(owner, path).header(HttpHeaders.ETAG);

    Http.Response refused = patch(owner, path, "{\"notify\": null}", accept, tagBefore);

    assertThat(refused.code()).isEqualTo(422);
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.CONTENT_LOCATION)).isEmpty();
    assertThat(refused.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(refused.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    if (BROWSER_ACCEPT.equals(accept)) {
      assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
      assertThat(refused.body()).contains("<h1>Contenu non traitable</h1>");
    } else {
      assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
          .isTrue();
      assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].pointer"))
          .containsExactly("#/notify");
      assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].detail"))
          .containsExactly("Il faut indiquer si la recherche envoie des notifications.");
    }
    assertThat(read(owner, path).header(HttpHeaders.ETAG)).isEqualTo(tagBefore);
  }

  /**
   * RFC 7396, section 2: a patch that is not an object would replace the whole search. The last
   * body is an object whose switch is a string, not a boolean.
   */
  static Stream<Arguments> malformedPatches() {
    return Stream.of("[]", "\"notify\"", "{\"notify\": \"yes\"}")
        .flatMap(body ->
            Stream.of(
                arguments(body, MediaType.APPLICATION_JSON_VALUE),
                arguments(body, BROWSER_ACCEPT)));
  }

  @ParameterizedTest(name = "{0}, {1}")
  @MethodSource("malformedPatches")
  @Req("H-13")
  void returns400WhenPatchIsMalformed(String body, String accept) {
    TestUsers.Registered owner = TestUsers.register(http, contract, "badpatch");
    String path = createSearch(owner);
    String tagBefore = read(owner, path).header(HttpHeaders.ETAG);

    Http.Response refused = patch(owner, path, body, accept, tagBefore);

    assertRefused(refused, accept, 400, "Requête incorrecte");
    assertThat(read(owner, path).header(HttpHeaders.ETAG)).isEqualTo(tagBefore);
  }

  /** The body is refused before the lookup: a malformed request answers 400 before 404. */
  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("H-13")
  void returns400BeforeLookupWhenPatchIsNotObject(String accept) {
    TestUsers.Registered owner = TestUsers.register(http, contract, "arraypatch");
    String unknown = contract.path("search", owner.id(), UUID.randomUUID());

    Http.Response refused = patch(owner, unknown, "[]", accept, "\"0-unknown\"");

    assertRefused(refused, accept, 400, "Requête incorrecte");
  }

  static Stream<Arguments> writesInBothAccepts() {
    return Stream.of(HttpMethod.PATCH, HttpMethod.DELETE)
        .flatMap(method ->
            Stream.of(
                arguments(method, MediaType.APPLICATION_JSON_VALUE),
                arguments(method, BROWSER_ACCEPT)));
  }

  /** A browser cannot come back to a PATCH or a DELETE after the login, so it gets the 401 page. */
  @ParameterizedTest(name = "{0} {1}")
  @MethodSource("writesInBothAccepts")
  @Req({"H-12", "H-13"})
  void returns401WhenWriterHasNoCredentials(HttpMethod method, String accept) {
    TestUsers.Registered owner = TestUsers.register(http, contract, "anonwrite");
    String path = createSearch(owner);
    String tagBefore = read(owner, path).header(HttpHeaders.ETAG);
    String body = method == HttpMethod.PATCH ? "{\"notify\": false}" : null;

    Http.Response refused =
        http.send(
            method,
            path,
            body,
            HttpHeaders.CONTENT_TYPE,
            MERGE_PATCH,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.IF_MATCH,
            tagBefore);

    assertRefused(refused, accept, 401, "Authentification requise");
    assertThat(refused.header(HttpHeaders.WWW_AUTHENTICATE))
        .isEqualTo("Basic realm=\"dons\", charset=\"UTF-8\"");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(read(owner, path).header(HttpHeaders.ETAG)).isEqualTo(tagBefore);
  }

  /** RFC 6585, section 3: a write with no If-Match could overwrite a change of another client. */
  @ParameterizedTest(name = "{0} {1}")
  @MethodSource("writesInBothAccepts")
  @Req({"H-09", "H-13"})
  void returns428WhenIfMatchIsMissing(HttpMethod method, String accept) {
    TestUsers.Registered owner = TestUsers.register(http, contract, "noifmatch");
    String path = createSearch(owner);
    String tagBefore = read(owner, path).header(HttpHeaders.ETAG);

    Http.Response refused = write(method, owner, path, accept);

    assertRefused(refused, accept, 428, "Précondition requise");
    assertThat(read(owner, path).header(HttpHeaders.ETAG)).isEqualTo(tagBefore);
  }

  /**
   * RFC 9110, section 13.1.4: a saved search has no modification date, so If-Unmodified-Since is
   * ignored, here a date after any creation, and the write has no precondition left.
   */
  @ParameterizedTest(name = "{0} {1}")
  @MethodSource("writesInBothAccepts")
  @Req({"H-09", "H-13"})
  void returns428WhenOnlyIfUnmodifiedSinceIsSent(HttpMethod method, String accept) {
    TestUsers.Registered owner = TestUsers.register(http, contract, "onlydate");
    String path = createSearch(owner);
    String tagBefore = read(owner, path).header(HttpHeaders.ETAG);

    Http.Response refused =
        write(
            method,
            owner,
            path,
            accept,
            HttpHeaders.IF_UNMODIFIED_SINCE,
            "Fri, 01 Jan 2100 00:00:00 GMT");

    assertRefused(refused, accept, 428, "Précondition requise");
    assertThat(read(owner, path).header(HttpHeaders.ETAG)).isEqualTo(tagBefore);
  }

  /** Another client changed the search after this tag was read: the write would lose its change. */
  @ParameterizedTest(name = "{0} {1}")
  @MethodSource("writesInBothAccepts")
  @Req({"H-09", "H-13"})
  void returns412WhenIfMatchIsStale(HttpMethod method, String accept) {
    TestUsers.Registered owner = TestUsers.register(http, contract, "staletag");
    String path = createSearch(owner);
    String stale = read(owner, path).header(HttpHeaders.ETAG);
    Http.Response other =
        patch(owner, path, "{\"notify\": false}", MediaTypes.HAL_JSON_VALUE, stale);
    assertThat(other.code()).isEqualTo(200);
    String tagBefore = read(owner, path).header(HttpHeaders.ETAG);

    Http.Response refused = write(method, owner, path, accept, HttpHeaders.IF_MATCH, stale);

    assertRefused(refused, accept, 412, "Précondition échouée");
    assertThat(read(owner, path).header(HttpHeaders.ETAG)).isEqualTo(tagBefore);
  }

  /**
   * The writer owns no search at the path: another user writes to the path of the owner; another
   * user writes to the search of the owner under his own path; the owner writes to an unknown id.
   */
  enum Foreign {
    PATH_OF_ANOTHER_USER,
    SEARCH_OF_ANOTHER_USER,
    UNKNOWN_ID
  }

  static Stream<Arguments> foreignWritesInBothAccepts() {
    return Stream.of(Foreign.values())
        .flatMap(foreign ->
            writesInBothAccepts().map(write -> arguments(foreign, write.get()[0], write.get()[1])));
  }

  @ParameterizedTest(name = "{0} {1} {2}")
  @MethodSource("foreignWritesInBothAccepts")
  @Req({"F-08", "H-11", "H-12", "H-13", "S-05"})
  void returns404WhenSearchIsNotTheWriters(Foreign foreign, HttpMethod method, String accept) {
    TestUsers.Registered owner = TestUsers.register(http, contract, "ownedsearch");
    String path = createSearch(owner);
    String tagBefore = read(owner, path).header(HttpHeaders.ETAG);
    String searchId = UriComponentsBuilder.fromPath(path).build().getPathSegments().getLast();
    TestUsers.Registered other = TestUsers.register(http, contract, "otherwriter");
    Http.Response refused =
        switch (foreign) {
          case PATH_OF_ANOTHER_USER ->
              write(method, other, path, accept, HttpHeaders.IF_MATCH, tagBefore);
          case SEARCH_OF_ANOTHER_USER ->
              write(
                  method,
                  other,
                  contract.path("search", other.id(), searchId),
                  accept,
                  HttpHeaders.IF_MATCH,
                  tagBefore);
          case UNKNOWN_ID ->
              write(
                  method,
                  owner,
                  contract.path("search", owner.id(), UUID.randomUUID()),
                  accept,
                  HttpHeaders.IF_MATCH,
                  tagBefore);
        };

    assertRefused(refused, accept, 404, "Non trouvé");
    assertThat(read(owner, path).header(HttpHeaders.ETAG)).isEqualTo(tagBefore);
  }

  /** The PATCH answers with a JSON representation only, so an HTML-only Accept gets 406. */
  @Test
  @Req({"H-05", "H-13"})
  void returns406WhenNoRepresentationIsAccepted() {
    TestUsers.Registered owner = TestUsers.register(http, contract, "htmlpatch");
    String path = createSearch(owner);
    String tagBefore = read(owner, path).header(HttpHeaders.ETAG);

    Http.Response refused =
        patch(owner, path, "{\"notify\": false}", MediaType.TEXT_HTML_VALUE, tagBefore);

    assertThat(refused.code()).isEqualTo(406);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.CONTENT_LOCATION)).isEmpty();
    assertThat(refused.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(refused.body()).contains("<h1>Non acceptable</h1>");
    List<String> links = refused.headerValues(HttpHeaders.LINK);
    assertThat(links).hasSize(3);
    for (String type :
        List.of("application/prs.hal-forms+json", "application/hal+json", "application/json")) {
      assertThat(links)
          .anySatisfy(link ->
              assertThat(link)
                  .contains(
                      "<" + http.url(path) + ">", "rel=\"alternate\"", "type=\"" + type + "\""));
    }
    Http.Response after = read(owner, path);
    assertThat(after.header(HttpHeaders.ETAG)).isEqualTo(tagBefore);
    assertThat(JsonPath.<Boolean>read(after.body(), "$.notify")).isTrue();
  }

  /** RFC 5789, section 2.2: a 415 to a PATCH names the patch formats in Accept-Patch. */
  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"H-06", "H-13"})
  void returns415WithAcceptPatchWhenContentTypeIsNotTaken(String accept) {
    TestUsers.Registered owner = TestUsers.register(http, contract, "jsonpatch");
    String path = createSearch(owner);
    String tagBefore = read(owner, path).header(HttpHeaders.ETAG);

    Http.Response refused =
        http.send(
            HttpMethod.PATCH,
            path,
            "{\"notify\": false}",
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.IF_MATCH,
            tagBefore,
            HttpHeaders.AUTHORIZATION,
            owner.account().basic());

    assertRefused(refused, accept, 415, "Type de média non pris en charge");
    assertThat(refused.headerValues(HttpHeaders.ACCEPT_PATCH)).containsExactly(MERGE_PATCH);
    assertThat(refused.headerValues(HttpHeaders.ACCEPT)).containsExactly(MERGE_PATCH);
    assertThat(refused.headerValues(HttpHeaders.CONTENT_LANGUAGE)).containsExactly("fr");
    Http.Response after = read(owner, path);
    assertThat(after.header(HttpHeaders.ETAG)).isEqualTo(tagBefore);
    assertThat(JsonPath.<Boolean>read(after.body(), "$.notify")).isTrue();
  }

  /**
   * Sends a write: PATCH turns the notifications off, DELETE has no body. The preconditions are
   * header names and values.
   */
  private Http.Response write(
      HttpMethod method,
      TestUsers.Registered writer,
      String path,
      String accept,
      String... preconditions) {
    List<String> headers =
        new ArrayList<>(
            List.of(
                HttpHeaders.ACCEPT, accept, HttpHeaders.AUTHORIZATION, writer.account().basic()));
    String body = null;
    if (method == HttpMethod.PATCH) {
      body = "{\"notify\": false}";
      headers.addAll(List.of(HttpHeaders.CONTENT_TYPE, MERGE_PATCH));
    }
    headers.addAll(List.of(preconditions));
    return http.send(method, path, body, headers.toArray(String[]::new));
  }

  private Http.Response patch(
      TestUsers.Registered owner, String path, String body, String accept, String tag) {
    return http.send(
        HttpMethod.PATCH,
        path,
        body,
        HttpHeaders.CONTENT_TYPE,
        MERGE_PATCH,
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.IF_MATCH,
        tag,
        HttpHeaders.AUTHORIZATION,
        owner.account().basic());
  }

  private String createSearch(TestUsers.Registered owner) {
    String path = TestSearches.create(http, contract, owner, LAMP_SEARCH);
    created.add(new Created(owner.account(), path));
    return path;
  }

  private Http.Response read(TestUsers.Registered owner, String path) {
    return http.get(
        path,
        HttpHeaders.ACCEPT,
        MediaTypes.HAL_JSON_VALUE,
        HttpHeaders.AUTHORIZATION,
        owner.account().basic());
  }
}
