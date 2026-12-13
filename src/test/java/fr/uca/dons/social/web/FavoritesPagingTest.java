package fr.uca.dons.social.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.PublishedListings;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestUsers;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponents;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Dominique, who keeps no fixture favourite, adds 21 new listings of Camille: one more than a page
 * of 20. The newest favourite comes first, so page 1 holds the last 20 added and page 2 the first.
 */
class FavoritesPagingTest extends FunctionalTest {

  private static final String HAL = MediaTypes.HAL_JSON_VALUE;
  private static final int FAVORITES = 21;

  private final PublishedListings published = new PublishedListings();
  private final List<String> listings = new ArrayList<>();
  private final List<String> favorites = new ArrayList<>();

  @BeforeEach
  void addTwentyOneFavorites() {
    for (int number = 1; number <= FAVORITES; number++) {
      String listing = publish(number);
      listings.add(listing);
      favorites.add(addAsFavorite(listing));
    }
  }

  @AfterEach
  void removeTheFavoritesAndTheListings() {
    for (String favorite : favorites) {
      http.send(
          HttpMethod.DELETE,
          favorite,
          null,
          HttpHeaders.AUTHORIZATION,
          TestUsers.DOMINIQUE.basic());
    }
    published.deleteAll(http, TestUsers.CAMILLE);
  }

  @Test
  @Req("H-15")
  void givesNextLinkWhenMoreFavoritesThanOnePage() {
    Http.Response first = readAsHal(contract.path("favorites", TestUsers.DOMINIQUE_ID));

    assertThat(first.code()).isEqualTo(200);
    assertThat(first.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(first.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(first.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(JsonPath.<List<String>>read(first.body(), "$._embedded.item[*]._links.related.href"))
        .isEqualTo(newestFirst().subList(0, 20));
    assertThat(JsonPath.<Map<String, Object>>read(first.body(), "$._links"))
        .containsOnlyKeys("self", "next");
    UriComponents next =
        UriComponentsBuilder.fromUriString(JsonPath.read(first.body(), "$._links.next.href"))
            .build();
    assertThat(next.getPath()).isEqualTo(contract.path("favorites", TestUsers.DOMINIQUE_ID));
    assertThat(next.getQueryParams()).containsOnlyKeys("after");
    assertThat(next.getQueryParams().getFirst("after")).matches("[A-Za-z0-9_-]+");
  }

  @Test
  @Req("H-15")
  void givesPrevLinkOnTheNextPage() {
    Http.Response first = readAsHal(contract.path("favorites", TestUsers.DOMINIQUE_ID));
    String next = JsonPath.read(first.body(), "$._links.next.href");

    Http.Response second = readAsHal(next);

    assertThat(second.code()).isEqualTo(200);
    assertThat(second.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(second.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(second.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(
            JsonPath.<List<String>>read(second.body(), "$._embedded.item[*]._links.related.href"))
        .containsExactly(listings.getFirst());
    assertThat(JsonPath.<Map<String, Object>>read(second.body(), "$._links"))
        .containsOnlyKeys("self", "prev");
    assertThat(JsonPath.<String>read(second.body(), "$._links.self.href")).isEqualTo(next);
    String prev = JsonPath.read(second.body(), "$._links.prev.href");
    UriComponents prevLink = UriComponentsBuilder.fromUriString(prev).build();
    assertThat(prevLink.getPath()).isEqualTo(contract.path("favorites", TestUsers.DOMINIQUE_ID));
    assertThat(prevLink.getQueryParams()).containsOnlyKeys("before");
    Http.Response back = readAsHal(prev);
    assertThat(back.code()).isEqualTo(200);
    assertThat(JsonPath.<List<String>>read(back.body(), "$._embedded.item[*]._links.related.href"))
        .isEqualTo(newestFirst().subList(0, 20));
  }

  /** The link carries the position of the edge, not a reference to a favourite that may go. */
  @Test
  @Req("H-15")
  void nextLinkStillWorksWhenTheEdgeFavoriteIsRemoved() {
    Http.Response first = readAsHal(contract.path("favorites", TestUsers.DOMINIQUE_ID));
    String next = JsonPath.read(first.body(), "$._links.next.href");
    List<String> firstListings =
        JsonPath.read(first.body(), "$._embedded.item[*]._links.related.href");
    assertThat(firstListings.getLast()).isEqualTo(listings.get(1));
    Http.Response removed =
        http.send(
            HttpMethod.DELETE,
            favorites.get(1),
            null,
            HttpHeaders.AUTHORIZATION,
            TestUsers.DOMINIQUE.basic());
    assertThat(removed.code()).isEqualTo(204);

    Http.Response second = readAsHal(next);

    assertThat(second.code()).isEqualTo(200);
    assertThat(second.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(second.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(
            JsonPath.<List<String>>read(second.body(), "$._embedded.item[*]._links.related.href"))
        .containsExactly(listings.getFirst());
  }

  /** JMustache writes {@code =} as {@code &#x3D;} in an attribute value. */
  @Test
  @Req("H-15")
  void pageCarriesNextLinkWhenMoreFavoritesThanOnePage() {
    String path = contract.path("favorites", TestUsers.DOMINIQUE_ID);
    String next = JsonPath.read(readAsHal(path).body(), "$._links.next.href");

    Http.Response first = readInABrowser(path);

    assertThat(first.code()).isEqualTo(200);
    assertThat(first.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(first.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(first.body())
        .containsOnlyOnce(
            "<a rel=\"next\" href=\"" + next.replace("=", "&#x3D;") + "\">Page suivante</a>")
        .doesNotContain("rel=\"prev\"");
  }

  /** JMustache writes {@code =} as {@code &#x3D;} in an attribute value. */
  @Test
  @Req("H-15")
  void pageCarriesPrevLinkOnTheNextPage() {
    String path = contract.path("favorites", TestUsers.DOMINIQUE_ID);
    String next = JsonPath.read(readAsHal(path).body(), "$._links.next.href");
    String prev = JsonPath.read(readAsHal(next).body(), "$._links.prev.href");

    Http.Response second = readInABrowser(next);

    assertThat(second.code()).isEqualTo(200);
    assertThat(second.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(second.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(second.body())
        .containsOnlyOnce(
            "<a rel=\"prev\" href=\"" + prev.replace("=", "&#x3D;") + "\">Page précédente</a>")
        .doesNotContain("rel=\"next\"");
  }

  private Http.Response readInABrowser(String path) {
    return http.get(
        path,
        HttpHeaders.ACCEPT,
        BROWSER_ACCEPT,
        HttpHeaders.AUTHORIZATION,
        TestUsers.DOMINIQUE.basic());
  }

  private Http.Response readAsHal(String path) {
    return http.get(
        path, HttpHeaders.ACCEPT, HAL, HttpHeaders.AUTHORIZATION, TestUsers.DOMINIQUE.basic());
  }

  private List<String> newestFirst() {
    return listings.reversed();
  }

  private String publish(int number) {
    Http.Response created =
        http.send(
            HttpMethod.POST,
            contract.path("listings"),
            """
            {"title": "Livre %02d",
             "description": "Un livre de poche.",
             "condition": "good",
             "zone": "63",
             "delivery": "hand",
             "keywords": []}
            """
                .formatted(number),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            HAL,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());
    assertThat(created.code()).isEqualTo(201);
    return published.add(created.header(HttpHeaders.LOCATION));
  }

  /**
   * Follows the favourite template of the listing, as a client does. It is the only template for a
   * user who is not the donor, so HAL-FORMS names it {@code default}.
   */
  private String addAsFavorite(String listing) {
    Http.Response read =
        http.get(
            listing,
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_FORMS_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.DOMINIQUE.basic());
    String favorite = JsonPath.read(read.body(), "$._templates.default.target");
    Http.Response added =
        http.send(
            HttpMethod.PUT,
            favorite,
            null,
            HttpHeaders.ACCEPT,
            HAL,
            HttpHeaders.AUTHORIZATION,
            TestUsers.DOMINIQUE.basic());
    assertThat(added.code()).isEqualTo(201);
    return favorite;
  }
}
