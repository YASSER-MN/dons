package fr.uca.dons.search.web;

import static fr.uca.dons.support.Refusals.assertRefused;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.EntityTags;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.PublishedListings;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestSearches;
import fr.uca.dons.support.TestUsers;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponentsBuilder;

class NotificationApiTest extends FunctionalTest {

  private static final String LANTERN_SEARCH =
      """
      {"text": "lanterne", "zone": "15", "keywords": [], "notify": true}
      """;

  private static final String LANTERN_LISTING =
      """
      {"title": "Lanterne tempête",
       "description": "Une lanterne à pétrole, verre intact.",
       "condition": "good",
       "zone": "15",
       "delivery": "hand",
       "keywords": []}
      """;

  private final PublishedListings published = new PublishedListings();
  private final List<Saved> saved = new ArrayList<>();

  /** A search that a test saved, deleted after the test by its owner with its notifications. */
  private record Saved(TestUsers.Account owner, String path) {}

  @AfterEach
  void deleteSearchesAndListings() {
    saved.forEach(search -> TestSearches.delete(http, search.owner(), search.path()));
    published.deleteAll(http, TestUsers.CAMILLE);
  }

  /** The item has no HTML page, so its headers name no alternate. */
  @Test
  @Req({"F-07", "H-07", "H-10"})
  void returnsNotificationOfOwner() {
    String path =
        contract.path(
            "notification",
            TestUsers.DOMINIQUE_ID,
            TestSearches.DOMINIQUE_SEARCH_ID,
            TestListings.BICYCLE_ID);

    Http.Response item =
        http.get(
            path,
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.DOMINIQUE.basic());

    assertThat(item.code()).isEqualTo(200);
    assertThat(item.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(item.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(item.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(item.header(HttpHeaders.ETAG)).matches(EntityTags.STRONG);
    assertThat(item.headerValues(HttpHeaders.LINK)).isEmpty();
    assertThat(JsonPath.<String>read(item.body(), "$._links.self.href")).isEqualTo(http.url(path));
    assertThat(JsonPath.<String>read(item.body(), "$._links.related.href"))
        .isEqualTo(http.url(contract.path("listing", TestListings.BICYCLE_ID)));
    assertThat(JsonPath.<String>read(item.body(), "$._links['dons:saved-search'].href"))
        .isEqualTo(
            http.url(
                contract.path("search", TestUsers.DOMINIQUE_ID, TestSearches.DOMINIQUE_SEARCH_ID)));
    assertThat(JsonPath.<String>read(item.body(), "$.listingTitle")).isEqualTo("Vélo de ville");
    assertThat(JsonPath.<String>read(item.body(), "$.createdAt")).isEqualTo("2026-03-02T09:15:00Z");
  }

  /** The unknown pair joins a search and a listing that each exist, but not together. */
  static Stream<Arguments> notificationsOfAnotherOrUnknown() {
    return Stream.of(MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT)
        .flatMap(accept ->
            Stream.of(
                arguments(
                    "path of another user",
                    TestUsers.CAMILLE,
                    TestSearches.DOMINIQUE_SEARCH_ID,
                    TestListings.BICYCLE_ID,
                    accept),
                arguments(
                    "unknown pair",
                    TestUsers.DOMINIQUE,
                    TestSearches.DOMINIQUE_SEARCH_ID,
                    TestListings.OLD_SECOND_ID,
                    accept)));
  }

  @ParameterizedTest(name = "{0}, {4}")
  @MethodSource("notificationsOfAnotherOrUnknown")
  @Req({"H-11", "H-12", "H-13"})
  void returns404WhenNotificationIsNotTheReaders(
      String name, TestUsers.Account reader, String searchId, String listingId, String accept) {
    Http.Response refused =
        http.get(
            contract.path("notification", TestUsers.DOMINIQUE_ID, searchId, listingId),
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.AUTHORIZATION,
            reader.basic());

    assertRefused(refused, accept, 404, "Non trouvé");
    assertThat(refused.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(refused.body()).doesNotContain("Vélo de ville", "Vase en verre");
  }

  /**
   * The notification exists, on the search of another user: the reader names it under the reader's
   * own path, which the owner check lets through.
   */
  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"H-11", "H-12", "H-13"})
  void returns404WhenNotificationIsOfSearchOfAnother(String accept) {
    TestUsers.Registered owner = TestUsers.register(http, contract, "notifiedother");
    String search = TestSearches.create(http, contract, owner, LANTERN_SEARCH);
    saved.add(new Saved(owner.account(), search));
    String listing = published.publish(http, contract, TestUsers.CAMILLE, LANTERN_LISTING);

    Http.Response refused =
        http.get(
            contract.path(
                "notification", TestUsers.DOMINIQUE_ID, lastSegment(search), lastSegment(listing)),
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.AUTHORIZATION,
            TestUsers.DOMINIQUE.basic());

    assertRefused(refused, accept, 404, "Non trouvé");
    assertThat(refused.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(refused.body()).doesNotContain("Lanterne");
  }

  @Test
  @Req({"H-12", "H-13"})
  void returns401WhenReaderHasNoCredentials() {
    Http.Response refused =
        http.get(
            contract.path(
                "notification",
                TestUsers.DOMINIQUE_ID,
                TestSearches.DOMINIQUE_SEARCH_ID,
                TestListings.BICYCLE_ID),
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE);

    assertThat(refused.code()).isEqualTo(401);
    assertThat(refused.header(HttpHeaders.WWW_AUTHENTICATE))
        .isEqualTo("Basic realm=\"dons\", charset=\"UTF-8\"");
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(JsonPath.<Integer>read(refused.body(), "$.status")).isEqualTo(401);
  }

  @Test
  @Req("H-12")
  void returns303ToLoginWhenReaderIsAnonymousBrowser() {
    String path =
        contract.path(
            "notification",
            TestUsers.DOMINIQUE_ID,
            TestSearches.DOMINIQUE_SEARCH_ID,
            TestListings.BICYCLE_ID);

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

  private static String lastSegment(String url) {
    return UriComponentsBuilder.fromUriString(url).build().getPathSegments().getLast();
  }
}
