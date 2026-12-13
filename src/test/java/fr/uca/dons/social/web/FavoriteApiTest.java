package fr.uca.dons.social.web;

import static fr.uca.dons.support.Refusals.assertRefused;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestUsers;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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

class FavoriteApiTest extends FunctionalTest {

  /** A favourite that a test may add, and the user who may remove it. */
  private record Added(String path, TestUsers.Account owner) {}

  private static final List<String> REPRESENTATIONS =
      List.of("application/prs.hal-forms+json", "application/hal+json", "application/json");

  private final List<Added> added = new ArrayList<>();

  @AfterEach
  void removeTheAddedFavorites() {
    for (Added favorite : added) {
      http.send(
          HttpMethod.DELETE,
          favorite.path(),
          null,
          HttpHeaders.AUTHORIZATION,
          favorite.owner().basic());
    }
  }

  @Test
  @Req("F-10")
  void returns201WithLocationWhenTheListingIsNotAFavorite() {
    String path = favoriteOfCamille(TestListings.TIE_LOWER_ID);

    Http.Response response = put(path, MediaTypes.HAL_JSON_VALUE);

    assertThat(response.code()).isEqualTo(201);
    assertThat(response.header(HttpHeaders.LOCATION)).isEqualTo(http.url(path));
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(response.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("private, no-cache");
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(response.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(response.headerValues(HttpHeaders.CONTENT_LOCATION)).isEmpty();
    assertThat(JsonPath.<String>read(response.body(), "$._links.self.href"))
        .isEqualTo(http.url(path));
    assertThat(JsonPath.<String>read(response.body(), "$._links.collection.href"))
        .isEqualTo(http.url(contract.path("favorites", TestUsers.CAMILLE_ID)));
    assertThat(JsonPath.<String>read(response.body(), "$._links.related.href"))
        .isEqualTo(http.url(contract.path("listing", TestListings.TIE_LOWER_ID)));
    assertThat(Instant.parse(JsonPath.read(response.body(), "$.addedAt"))).isNotNull();
  }

  /**
   * The favourite template of a listing declares no property, and a generic HAL-FORMS client still
   * sends an empty JSON object with its content type.
   */
  @Test
  @Req({"F-10", "T-09"})
  void returns201WhenAHalFormsClientSendsAnEmptyJsonObject() {
    String path = favoriteOfCamille(TestListings.TIE_LOWER_ID);

    Http.Response response =
        http.send(
            HttpMethod.PUT,
            path,
            "{}",
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(response.code()).isEqualTo(201);
    assertThat(response.header(HttpHeaders.LOCATION)).isEqualTo(http.url(path));
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(JsonPath.<String>read(response.body(), "$._links.self.href"))
        .isEqualTo(http.url(path));
  }

  /** A body of length zero is no content, whatever its type (RFC 9110, section 8.6). */
  @Test
  @Req("F-10")
  void returns201WhenTheBodyIsEmptyWithAnotherType() {
    String path = favoriteOfCamille(TestListings.TIE_LOWER_ID);

    Http.Response response =
        http.send(
            HttpMethod.PUT,
            path,
            "",
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_OCTET_STREAM_VALUE,
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(response.code()).isEqualTo(201);
    assertThat(response.header(HttpHeaders.LOCATION)).isEqualTo(http.url(path));
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(JsonPath.<String>read(response.body(), "$._links.self.href"))
        .isEqualTo(http.url(path));
  }

  /** A client that follows the favourite template of a listing may accept HAL-FORMS only. */
  @Test
  @Req({"F-10", "T-09"})
  void returns201WithTheDeleteTemplateWhenTheClientAcceptsOnlyHalForms() {
    String path = favoriteOfCamille(TestListings.TIE_LOWER_ID);

    Http.Response response = put(path, MediaTypes.HAL_FORMS_JSON_VALUE);

    assertThat(response.code()).isEqualTo(201);
    assertThat(response.header(HttpHeaders.LOCATION)).isEqualTo(http.url(path));
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_FORMS_JSON)).isTrue();
    assertThat(response.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("private, no-cache");
    assertThat(JsonPath.<String>read(response.body(), "$._templates.default.method"))
        .isEqualTo("DELETE");
  }

  @Test
  @Req({"F-10", "H-05"})
  void returns406AndAddsNothingWhenAcceptIsHtml() {
    String path = favoriteOfCamille(TestListings.TIE_LOWER_ID);

    Http.Response refused = put(path, MediaType.TEXT_HTML_VALUE);

    assertThat(refused.code()).isEqualTo(406);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(refused.body()).contains("<h1>Non acceptable</h1>");
    List<String> links = refused.headerValues(HttpHeaders.LINK);
    assertTheAlternates(path, links, REPRESENTATIONS);
    Http.Response read =
        http.send(
            HttpMethod.GET,
            path,
            null,
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());
    assertThat(read.code()).isEqualTo(404);
  }

  @Test
  @Req({"F-10", "H-09"})
  void returns200WithContentLocationWhenTheListingIsAlreadyAFavorite() {
    String path = favoriteOfCamille(TestListings.TIE_HIGHER_ID);
    Http.Response first = put(path, MediaTypes.HAL_JSON_VALUE);

    Http.Response response = put(path, MediaTypes.HAL_JSON_VALUE);

    assertThat(first.code()).isEqualTo(201);
    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CONTENT_LOCATION)).isEqualTo(http.url(path));
    assertThat(response.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(response.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("private, no-cache");
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(response.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertTheAlternates(
        path,
        response.headerValues(HttpHeaders.LINK),
        List.of("application/prs.hal-forms+json", "application/json"));
    assertThat(response.body()).isEqualTo(first.body());
  }

  /** Each representation links to the others (RFC 8288, relation "alternate"). */
  @ParameterizedTest
  @ValueSource(
      strings = {
        MediaTypes.HAL_FORMS_JSON_VALUE,
        MediaTypes.HAL_JSON_VALUE,
        MediaType.APPLICATION_JSON_VALUE
      })
  @Req({"F-10", "T-08"})
  void linksTheOtherRepresentationsWhenItAddsTheFavorite(String accept) {
    String path = favoriteOfCamille(TestListings.TIE_LOWER_ID);

    Http.Response response = put(path, accept);

    assertThat(response.code()).isEqualTo(201);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.parseMediaType(accept)))
        .isTrue();
    assertTheAlternates(
        path,
        response.headerValues(HttpHeaders.LINK),
        REPRESENTATIONS.stream().filter(type -> !type.equals(accept)).toList());
    assertThat(Instant.parse(JsonPath.read(response.body(), "$.addedAt"))).isNotNull();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        MediaTypes.HAL_FORMS_JSON_VALUE,
        MediaTypes.HAL_JSON_VALUE,
        MediaType.APPLICATION_JSON_VALUE
      })
  @Req({"F-10", "T-08"})
  void linksTheOtherRepresentationsWhenItReturnsTheFavorite(String accept) {
    String path = favoriteOfCamille(TestListings.MARKUP_ID);
    put(path, MediaTypes.HAL_JSON_VALUE);

    Http.Response response =
        http.get(
            path, HttpHeaders.ACCEPT, accept, HttpHeaders.AUTHORIZATION, TestUsers.CAMILLE.basic());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.parseMediaType(accept)))
        .isTrue();
    assertTheAlternates(
        path,
        response.headerValues(HttpHeaders.LINK),
        REPRESENTATIONS.stream().filter(type -> !type.equals(accept)).toList());
    assertThat(Instant.parse(JsonPath.read(response.body(), "$.addedAt"))).isNotNull();
  }

  /**
   * The PUT reads no body. A body of a type that the row does not name gets 415 (RFC 9110, section
   * 15.5.16), before the favourite is stored.
   */
  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"F-10", "H-06"})
  void returns415AndAddsNothingWhenTheBodyIsPlainText(String accept) {
    String path = favoriteOfCamille(TestListings.TIE_LOWER_ID);

    Http.Response refused =
        http.send(
            HttpMethod.PUT,
            path,
            "favori",
            HttpHeaders.CONTENT_TYPE,
            MediaType.TEXT_PLAIN_VALUE,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertRefused(refused, accept, 415, "Type de média non pris en charge");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    Http.Response read =
        http.get(
            path,
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());
    assertThat(read.code()).isEqualTo(404);
  }

  static Stream<Arguments> missingListingsInBothFormats() {
    return Stream.of(TestListings.NO_SUCH_ID, TestListings.DELETED_ID)
        .flatMap(listingId ->
            Stream.of(MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT)
                .map(accept -> arguments(listingId, accept)));
  }

  /**
   * No cleanup: camille keeps the deleted listing in db/testdata, and a DELETE would remove that
   * row.
   */
  @ParameterizedTest(name = "{0} {1}")
  @MethodSource("missingListingsInBothFormats")
  @Req({"F-10", "H-11"})
  void returns404WhenTheListingIsMissing(String listingId, String accept) {
    String path = contract.path("favorite", TestUsers.CAMILLE_ID, listingId);

    Http.Response refused = put(path, accept);

    assertRefused(refused, accept, 404, "Non trouvé");
  }

  /** One listing for each format, so that the two cases never share a pair. */
  static Stream<Arguments> favoritesOfDominiqueInBothFormats() {
    return Stream.of(
        arguments(MediaType.APPLICATION_JSON_VALUE, TestListings.TIE_LOWER_ID),
        arguments(BROWSER_ACCEPT, TestListings.TIE_HIGHER_ID));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("favoritesOfDominiqueInBothFormats")
  @Req({"H-11", "H-12"})
  void returns404ForTheFavoriteOfAnotherUser(String accept, String listingId) {
    String path = contract.path("favorite", TestUsers.DOMINIQUE_ID, listingId);
    added.add(new Added(path, TestUsers.DOMINIQUE));

    Http.Response refused = put(path, accept, TestUsers.CAMILLE);

    assertRefused(refused, accept, 404, "Non trouvé");
    assertThat(put(path, MediaTypes.HAL_JSON_VALUE, TestUsers.DOMINIQUE).code()).isEqualTo(201);
  }

  @Test
  @Req({"F-10", "H-10"})
  void returnsTheDeleteTemplateWithHalForms() {
    String path = favoriteOfCamille(TestListings.MARKUP_ID);
    put(path, MediaTypes.HAL_JSON_VALUE);

    Http.Response response =
        http.get(
            path,
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_FORMS_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_FORMS_JSON)).isTrue();
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("private, no-cache");
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$._templates"))
        .containsOnlyKeys("default");
    assertThat(JsonPath.<String>read(response.body(), "$._templates.default.method"))
        .isEqualTo("DELETE");
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$._templates.default"))
        .doesNotContainKey("target");
    assertThat(JsonPath.<String>read(response.body(), "$._links.self.href"))
        .isEqualTo(http.url(path));
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"H-11", "H-12"})
  void returns404WhenAnotherUserReadsTheFavorite(String accept) {
    String path = favoriteOfDominique(TestListings.TIE_LOWER_ID);

    Http.Response refused =
        http.get(
            path, HttpHeaders.ACCEPT, accept, HttpHeaders.AUTHORIZATION, TestUsers.CAMILLE.basic());

    assertRefused(refused, accept, 404, "Non trouvé");
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"H-11", "H-12"})
  void returns404WhenAnotherUserRemovesTheFavorite(String accept) {
    String path = favoriteOfDominique(TestListings.TIE_LOWER_ID);

    Http.Response refused =
        http.send(
            HttpMethod.DELETE,
            path,
            null,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertRefused(refused, accept, 404, "Non trouvé");
    Http.Response kept =
        http.get(
            path,
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.DOMINIQUE.basic());
    assertThat(kept.code()).isEqualTo(200);
  }

  @Test
  @Req({"F-10", "H-10"})
  void returnsTheFavoriteWithItsLinks() {
    String path = favoriteOfCamille(TestListings.MARKUP_ID);
    Http.Response stored = put(path, MediaTypes.HAL_JSON_VALUE);

    Http.Response response =
        http.get(
            path,
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(response.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("private, no-cache");
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(response.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(response.headerValues(HttpHeaders.CONTENT_LOCATION)).isEmpty();
    assertThat(JsonPath.<String>read(response.body(), "$._links.self.href"))
        .isEqualTo(http.url(path));
    assertThat(JsonPath.<String>read(response.body(), "$._links.collection.href"))
        .isEqualTo(http.url(contract.path("favorites", TestUsers.CAMILLE_ID)));
    assertThat(JsonPath.<String>read(response.body(), "$._links.related.href"))
        .isEqualTo(http.url(contract.path("listing", TestListings.MARKUP_ID)));
    assertThat(JsonPath.<String>read(response.body(), "$.addedAt"))
        .isEqualTo(JsonPath.<String>read(stored.body(), "$.addedAt"));
    assertThat(response.body()).doesNotContain("_templates");
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"F-10", "H-11"})
  void returns404WhenTheListingIsNotAFavorite(String accept) {
    Http.Response refused =
        http.get(
            favoriteOfCamille(TestListings.BICYCLE_ID),
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertRefused(refused, accept, 404, "Non trouvé");
  }

  @Test
  @Req({"F-10", "H-09"})
  void returns204AndRemovesTheFavorite() {
    String path = favoriteOfCamille(TestListings.LAMP_ID);
    put(path, MediaTypes.HAL_JSON_VALUE);

    Http.Response removed =
        http.send(
            HttpMethod.DELETE,
            path,
            null,
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(removed.code()).isEqualTo(204);
    assertThat(removed.body()).isEmpty();
    assertThat(removed.headerValues(HttpHeaders.CONTENT_TYPE)).isEmpty();
    assertThat(removed.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(removed.headerValues(HttpHeaders.ETAG)).isEmpty();
    Http.Response read =
        http.get(
            path,
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());
    assertThat(read.code()).isEqualTo(404);
  }

  @Test
  @Req("F-10")
  void returns204WhenTheListingIsNotAFavorite() {
    Http.Response removed =
        http.send(
            HttpMethod.DELETE,
            favoriteOfCamille(TestListings.BICYCLE_ID),
            null,
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(removed.code()).isEqualTo(204);
    assertThat(removed.body()).isEmpty();
    assertThat(removed.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
  }

  @Test
  @Req("H-12")
  void returns401WhenAnAnonymousApiClientReads() {
    String path = favoriteOfCamille(TestListings.TIE_LOWER_ID);
    put(path, MediaTypes.HAL_JSON_VALUE);

    Http.Response refused = http.get(path, HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);

    assertRefused(refused, MediaType.APPLICATION_JSON_VALUE, 401, "Authentification requise");
    assertThat(refused.header(HttpHeaders.WWW_AUTHENTICATE)).startsWith("Basic ");
  }

  @Test
  @Req("H-12")
  void returns401WhenAnAnonymousApiClientAsksForTheHeaders() {
    String path = favoriteOfCamille(TestListings.TIE_LOWER_ID);
    put(path, MediaTypes.HAL_JSON_VALUE);

    Http.Response refused =
        http.send(
            HttpMethod.HEAD, path, null, HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);

    assertThat(refused.code()).isEqualTo(401);
    assertThat(refused.header(HttpHeaders.WWW_AUTHENTICATE)).startsWith("Basic ");
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(refused.body()).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("H-12")
  void returns401WhenAnAnonymousClientRemoves(String accept) {
    String path = favoriteOfCamille(TestListings.TIE_LOWER_ID);
    put(path, MediaTypes.HAL_JSON_VALUE);

    Http.Response refused = http.send(HttpMethod.DELETE, path, null, HttpHeaders.ACCEPT, accept);

    assertRefused(refused, accept, 401, "Authentification requise");
    assertThat(refused.header(HttpHeaders.WWW_AUTHENTICATE)).startsWith("Basic ");
    Http.Response kept =
        http.get(
            path,
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());
    assertThat(kept.code()).isEqualTo(200);
  }

  @Test
  @Req("H-12")
  void returns303ToTheLoginPageWhenAnAnonymousBrowserReads() {
    String path = favoriteOfCamille(TestListings.TIE_LOWER_ID);
    put(path, MediaTypes.HAL_JSON_VALUE);

    Http.Response answer = http.get(path, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.header(HttpHeaders.LOCATION))
        .isEqualTo(
            UriComponentsBuilder.fromUriString(http.url(contract.path("login")))
                .queryParam("ref", URLEncoder.encode(path, StandardCharsets.UTF_8))
                .build(true)
                .toUriString());
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.headerValues(HttpHeaders.WWW_AUTHENTICATE)).isEmpty();
    assertThat(answer.body()).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("H-12")
  void returns401WhenAnAnonymousClientAdds(String accept) {
    String path = favoriteOfCamille(TestListings.TIE_LOWER_ID);

    Http.Response refused = http.send(HttpMethod.PUT, path, null, HttpHeaders.ACCEPT, accept);

    assertRefused(refused, accept, 401, "Authentification requise");
    assertThat(refused.header(HttpHeaders.WWW_AUTHENTICATE)).startsWith("Basic ");
  }

  private String favoriteOfCamille(String listingId) {
    String path = contract.path("favorite", TestUsers.CAMILLE_ID, listingId);
    added.add(new Added(path, TestUsers.CAMILLE));
    return path;
  }

  /** A favourite that dominique holds before the test acts as camille. */
  private String favoriteOfDominique(String listingId) {
    String path = contract.path("favorite", TestUsers.DOMINIQUE_ID, listingId);
    added.add(new Added(path, TestUsers.DOMINIQUE));
    assertThat(put(path, MediaTypes.HAL_JSON_VALUE, TestUsers.DOMINIQUE).code()).isEqualTo(201);
    return path;
  }

  private void assertTheAlternates(String path, List<String> links, List<String> types) {
    assertThat(links).hasSize(types.size());
    for (String type : types) {
      assertThat(links)
          .anySatisfy(link ->
              assertThat(link)
                  .contains(
                      "<" + http.url(path) + ">", "rel=\"alternate\"", "type=\"" + type + "\""));
    }
  }

  private Http.Response put(String path, String accept) {
    return put(path, accept, TestUsers.CAMILLE);
  }

  /** A PUT with HTTP Basic and no body: the pair is the whole state. */
  private Http.Response put(String path, String accept, TestUsers.Account user) {
    return http.send(
        HttpMethod.PUT,
        path,
        null,
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.AUTHORIZATION,
        user.basic());
  }
}
