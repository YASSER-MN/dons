package fr.uca.dons.search.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.PublishedListings;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestSearches;
import fr.uca.dons.support.TestUsers;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "dons.notifications.enabled=false")
class NotificationSwitchOffTest extends FunctionalTest {

  private static final String CANDLESTICK_SEARCH =
      """
      {"text": "bougeoir", "keywords": [], "notify": true}
      """;

  private static final String CANDLESTICK_LISTING =
      """
      {"title": "Bougeoir en laiton",
       "description": "Un bougeoir à trois branches.",
       "condition": "very-good",
       "zone": "03",
       "delivery": "hand",
       "keywords": []}
      """;

  private final PublishedListings published = new PublishedListings();
  private TestUsers.Registered owner;
  private String search;

  @AfterEach
  void deleteSearchAndListing() {
    TestSearches.delete(http, owner.account(), search);
    published.deleteAll(http, TestUsers.CAMILLE);
  }

  /** The owner is registered for this test, so the only listing that could reach it is this one. */
  @Test
  @Req("F-09")
  void listsNoNotificationWhenNotificationsAreDisabled() {
    owner = TestUsers.register(http, contract, "switchoff");
    search = TestSearches.create(http, contract, owner, CANDLESTICK_SEARCH);

    published.publish(http, contract, TestUsers.CAMILLE, CANDLESTICK_LISTING);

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
    assertThat(JsonPath.<Map<String, Object>>read(page.body(), "$")).containsOnlyKeys("_links");
  }
}
