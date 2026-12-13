package fr.uca.dons.social.web;

import static fr.uca.dons.support.Refusals.assertRefused;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestFavorites;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestUsers;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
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

class FavoritesApiTest extends FunctionalTest {

  @ParameterizedTest(name = "{0}")
  @ValueSource(strings = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
  @Req({"F-10", "H-10"})
  void returnsTheFavoritesNewestFirstWithoutDeletedListings(String accept) {
    String path = contract.path("favorites", TestUsers.CAMILLE_ID);
    String newer = http.url(contract.path("listing", TestListings.PERCENT_ID));
    String older = http.url(contract.path("listing", TestListings.UNDERSCORE_AND_BACKSLASH_ID));
    String deleted = http.url(contract.path("listing", TestListings.DELETED_ID));

    Http.Response response =
        http.get(
            path, HttpHeaders.ACCEPT, accept, HttpHeaders.AUTHORIZATION, TestUsers.CAMILLE.basic());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.parseMediaType(accept)))
        .isTrue();
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("private, no-cache");
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(response.header(HttpHeaders.ETAG)).startsWith("W/\"0-");
    assertThat(response.headerValues(HttpHeaders.LINK))
        .singleElement()
        .satisfies(link ->
            assertThat(link)
                .contains("<" + http.url(path) + ">", "rel=\"alternate\"", "type=\"text/html\""));
    assertThat(JsonPath.<String>read(response.body(), "$._links.self.href"))
        .isEqualTo(http.url(path));
    List<String> listings =
        JsonPath.read(response.body(), "$._embedded.item[*]._links.related.href");
    assertThat(listings).doesNotContain(deleted);
    assertThat(listings.stream().filter(List.of(newer, older)::contains).toList())
        .containsExactly(newer, older);
    Map<String, Object> first = item(response, newer);
    assertThat(first).containsEntry("title", "Pull 100% laine");
    assertThat(first).containsEntry("addedAt", TestFavorites.NEWER_ADDED_AT);
    assertThat(JsonPath.<String>read(first, "$._links.self.href"))
        .isEqualTo(
            http.url(contract.path("favorite", TestUsers.CAMILLE_ID, TestListings.PERCENT_ID)));
    Map<String, Object> second = item(response, older);
    assertThat(second).containsEntry("title", "Pot de fleur");
    assertThat(second).containsEntry("addedAt", TestFavorites.OLDER_ADDED_AT);
  }

  @Test
  @Req({"H-11", "H-12"})
  void returns404ForTheFavoritesOfAnotherUser() {
    Http.Response refused =
        http.get(
            contract.path("favorites", TestUsers.CAMILLE_ID),
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.DOMINIQUE.basic());

    assertRefused(refused, MediaType.APPLICATION_JSON_VALUE, 404, "Non trouvé");
    assertThat(refused.body()).doesNotContain("Pull 100% laine", "Pot de fleur");
  }

  /**
   * The query is percent-encoded, so the server reads the cursor itself and no syntax filter
   * refuses it first. Dominique reads the list of Camille: the 400 comes before the owner check.
   */
  @ParameterizedTest(name = "{0} {1} {2}")
  @MethodSource("malformedCursorQueries")
  @Req("H-13")
  void returns400WhenTheCursorQueryIsMalformed(
      TestUsers.Account account, String query, String accept) {
    String path =
        UriComponentsBuilder.fromPath(contract.path("favorites", TestUsers.CAMILLE_ID))
            .query(query)
            .encode()
            .toUriString();

    Http.Response refused =
        http.get(path, HttpHeaders.ACCEPT, accept, HttpHeaders.AUTHORIZATION, account.basic());

    assertRefused(refused, accept, 400, "Requête incorrecte");
    assertThat(refused.body()).doesNotContain("Pull 100% laine", "Pot de fleur");
  }

  static Stream<Arguments> malformedCursorQueries() {
    List<Arguments> cases = new ArrayList<>();
    for (String accept : List.of(MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT)) {
      cases.add(Arguments.of(Named.of("Camille", TestUsers.CAMILLE), "after=%%%", accept));
      // The Base64 text of "x y": it decodes, but holds no instant.
      cases.add(Arguments.of(Named.of("Camille", TestUsers.CAMILLE), "after=eCB5", accept));
      cases.add(
          Arguments.of(Named.of("Camille", TestUsers.CAMILLE), "after=eCB5&before=eCB5", accept));
      // Instant.MAX: Instant.parse takes it, no database column holds it.
      cases.add(
          Arguments.of(
              Named.of("Camille", TestUsers.CAMILLE),
              "after=" + encoded("+1000000000-12-31T23:59:59Z " + new UUID(0, 0)),
              accept));
      cases.add(Arguments.of(Named.of("Dominique", TestUsers.DOMINIQUE), "after=%%%", accept));
    }
    return cases.stream();
  }

  private static String encoded(String text) {
    return Base64.getUrlEncoder()
        .withoutPadding()
        .encodeToString(text.getBytes(StandardCharsets.UTF_8));
  }

  @Test
  @Req("H-12")
  void returns401WhenAnAnonymousApiClientReads() {
    Http.Response refused =
        http.get(
            contract.path("favorites", TestUsers.CAMILLE_ID),
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE);

    assertThat(refused.code()).isEqualTo(401);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(refused.header(HttpHeaders.WWW_AUTHENTICATE)).startsWith("Basic");
    assertThat(refused.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(refused.body()).doesNotContain("Pull 100% laine", "Pot de fleur");
  }

  @Test
  @Req("H-12")
  void returns401WhenAnAnonymousApiClientAsksForTheHeaders() {
    Http.Response refused =
        http.send(
            HttpMethod.HEAD,
            contract.path("favorites", TestUsers.CAMILLE_ID),
            null,
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE);

    assertThat(refused.code()).isEqualTo(401);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(refused.header(HttpHeaders.WWW_AUTHENTICATE)).startsWith("Basic");
    assertThat(refused.body()).isEmpty();
  }

  private static Map<String, Object> item(Http.Response response, String listing) {
    List<Map<String, Object>> items =
        JsonPath.read(
            response.body(), "$._embedded.item[?(@._links.related.href == '" + listing + "')]");
    assertThat(items).hasSize(1);
    return items.get(0);
  }
}
