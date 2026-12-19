package fr.uca.dons.search.web;

import static fr.uca.dons.support.Refusals.assertRefused;
import static fr.uca.dons.support.Refusals.loginWithRef;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.EntityTags;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.PublishedListings;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.SavedSearches;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestNotifications;
import fr.uca.dons.support.TestSearches;
import fr.uca.dons.support.TestUsers;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class NotificationsApiTest extends FunctionalTest {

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

  private static final String TOP_SEARCH =
      """
      {"text": "toupie", "zone": "43", "keywords": [], "notify": true}
      """;

  private final PublishedListings published = new PublishedListings();
  private final SavedSearches saved = new SavedSearches();

  @AfterEach
  void deleteSearchesAndListings() {
    saved.deleteAll(http);
    published.deleteAll(http, TestUsers.CAMILLE);
  }

  /** The owner is registered for this test, so the new listing is the only one in the list. */
  @Test
  @Req("F-07")
  void listsNotificationWhenMatchingListingIsPublished() {
    TestUsers.Registered owner = TestUsers.register(http, contract, "notified");
    String search = saved.create(http, contract, owner, LANTERN_SEARCH);

    String listing = published.publish(http, contract, TestUsers.CAMILLE, LANTERN_LISTING);

    Http.Response page =
        http.get(
            contract.path("notifications", owner.id()),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            owner.account().basic());
    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(JsonPath.<List<String>>read(page.body(), "$._embedded.item[*]._links.related.href"))
        .containsExactly(listing);
    assertThat(
            JsonPath.<List<String>>read(
                page.body(), "$._embedded.item[*]._links['dons:saved-search'].href"))
        .containsExactly(http.url(search));
    assertThat(JsonPath.<List<String>>read(page.body(), "$._embedded.item[*].listingTitle"))
        .containsExactly("Lanterne tempête");
  }

  /** Both listings match the search; only the one that stays is listed. */
  @Test
  void leavesOutDeletedListing() {
    TestUsers.Registered owner = TestUsers.register(http, contract, "notideleted");
    saved.create(http, contract, owner, TOP_SEARCH);
    String kept = published.publish(http, contract, TestUsers.CAMILLE, top("Toupie en bois"));
    PublishedListings deleted = new PublishedListings();
    deleted.publish(http, contract, TestUsers.CAMILLE, top("Toupie en métal"));
    deleted.deleteAll(http, TestUsers.CAMILLE);

    Http.Response page =
        http.get(
            contract.path("notifications", owner.id()),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            owner.account().basic());

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(JsonPath.<List<String>>read(page.body(), "$._embedded.item[*]._links.related.href"))
        .containsExactly(kept);
    assertThat(JsonPath.<List<String>>read(page.body(), "$._embedded.item[*].listingTitle"))
        .containsExactly("Toupie en bois");
  }

  /** The listing matches both searches; the notification of the deleted one goes with it. */
  @Test
  void dropsNotificationsOfDeletedSearch() {
    TestUsers.Registered owner = TestUsers.register(http, contract, "notidropped");
    String dropped = TestSearches.create(http, contract, owner, TOP_SEARCH);
    String kept =
        saved.create(
            http, contract, owner, "{\"text\": \"bois\", \"keywords\": [], \"notify\": true}");
    String listing = published.publish(http, contract, TestUsers.CAMILLE, top("Toupie en bois"));

    TestSearches.delete(http, owner.account(), dropped);

    Http.Response page =
        http.get(
            contract.path("notifications", owner.id()),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            owner.account().basic());
    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(
            JsonPath.<List<String>>read(
                page.body(), "$._embedded.item[*]._links['dons:saved-search'].href"))
        .containsExactly(http.url(kept));
    assertThat(JsonPath.<List<String>>read(page.body(), "$._embedded.item[*]._links.related.href"))
        .containsExactly(listing);
  }

  /** Every search of dominique has notify off, so the list holds the fixture rows only. */
  @Test
  @Req({"F-07", "H-07", "H-10"})
  void listsNotificationsOfOwner() {
    String notifications = contract.path("notifications", TestUsers.DOMINIQUE_ID);

    Http.Response page =
        http.get(
            notifications,
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.DOMINIQUE.basic());

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(page.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(page.header(HttpHeaders.ETAG)).matches(EntityTags.STRONG);
    assertThat(JsonPath.<String>read(page.body(), "$._links.self.href"))
        .isEqualTo(http.url(notifications));
    assertThat(JsonPath.<List<String>>read(page.body(), "$._embedded.item[*]._links.self.href"))
        .containsExactlyElementsOf(
            TestNotifications.OF_DOMINIQUE.stream()
                .map(key ->
                    http.url(
                        contract.path(
                            "notification",
                            TestUsers.DOMINIQUE_ID,
                            key.searchId(),
                            key.listingId())))
                .toList());
    String first = "$._embedded.item[0]";
    assertThat(JsonPath.<String>read(page.body(), first + ".listingTitle"))
        .isEqualTo("Vélo de ville");
    assertThat(JsonPath.<String>read(page.body(), first + ".createdAt"))
        .isEqualTo("2026-03-02T09:15:00Z");
    assertThat(JsonPath.<String>read(page.body(), first + "._links.related.href"))
        .isEqualTo(http.url(contract.path("listing", TestListings.BICYCLE_ID)));
    assertThat(JsonPath.<String>read(page.body(), first + "._links['dons:saved-search'].href"))
        .isEqualTo(
            http.url(
                contract.path(
                    "search", TestUsers.DOMINIQUE_ID, TestSearches.DOMINIQUE_QUIET_SEARCH_ID)));
    assertThat(JsonPath.<List<String>>read(page.body(), "$._embedded.item[*].listingTitle"))
        .containsExactly("Vélo de ville", "Vélo de ville", "Jeu de société", "Vase en verre");
  }

  @Test
  void definesThePrefixOfTheRelationsOfTheNotifications() {
    Http.Response page =
        http.get(
            contract.path("notifications", TestUsers.DOMINIQUE_ID),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.DOMINIQUE.basic());

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(JsonPath.<List<String>>read(page.body(), "$..curies[*].name"))
        .containsExactly("dons");
  }

  private static String top(String title) {
    return """
    {"title": "%s",
     "description": "Une toupie pour enfant.",
     "condition": "good",
     "zone": "43",
     "delivery": "hand",
     "keywords": []}
    """
        .formatted(title);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"H-11", "H-12", "H-13"})
  void returns404WhenReaderIsAnother(String accept) {
    Http.Response refused =
        http.get(
            contract.path("notifications", TestUsers.DOMINIQUE_ID),
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertRefused(refused, accept, 404, "Non trouvé");
    assertThat(refused.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(refused.body()).doesNotContain("Vélo de ville");
  }

  @Test
  @Req({"H-12", "H-13"})
  void returns401WhenReaderHasNoCredentials() {
    Http.Response refused =
        http.get(
            contract.path("notifications", TestUsers.DOMINIQUE_ID),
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
    String path = contract.path("notifications", TestUsers.DOMINIQUE_ID);

    Http.Response answer = http.get(path, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.header(HttpHeaders.LOCATION))
        .isEqualTo(loginWithRef(http.url(contract.path("login")), path));
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.headerValues(HttpHeaders.WWW_AUTHENTICATE)).isEmpty();
    assertThat(answer.body()).isEmpty();
  }
}
