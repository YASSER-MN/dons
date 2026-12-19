package fr.uca.dons.search.web;

import static fr.uca.dons.support.Refusals.assertRefused;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.AtomDocument;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.PublishedListings;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.SavedSearches;
import fr.uca.dons.support.TestUsers;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponents;
import org.springframework.web.util.UriComponentsBuilder;
import org.w3c.dom.Element;

/**
 * Camille publishes 21 listings, one more than a page, that match a saved search of a user
 * registered for the test, so only the rows of the test are on its pages.
 */
class NotificationsPagingTest extends FunctionalTest {

  private static final String HAL = MediaTypes.HAL_JSON_VALUE;
  private static final int LISTINGS = 21;

  private static final String NOTEBOOK_SEARCH =
      """
      {"text": "carnet", "zone": "03", "keywords": [], "notify": true}
      """;

  private final PublishedListings published = new PublishedListings();
  private final List<String> listings = new ArrayList<>();
  private final SavedSearches saved = new SavedSearches();
  private TestUsers.Registered owner;

  @BeforeEach
  void registerOwner() {
    owner = TestUsers.register(http, contract, "notipaging");
  }

  @AfterEach
  void deleteSearchAndListings() {
    saved.deleteAll(http);
    published.deleteAll(http, TestUsers.CAMILLE);
  }

  @Test
  @Req("H-15")
  void followsNextAndPreviousLinks() {
    saved.create(http, contract, owner, NOTEBOOK_SEARCH);
    for (int number = 1; number <= LISTINGS; number++) {
      listings.add(published.publish(http, contract, TestUsers.CAMILLE, notebook(number)));
    }
    String path = contract.path("notifications", owner.id());
    Http.Response first = readAsHal(path);
    assertThat(first.code()).isEqualTo(200);
    assertThat(listingsOf(first)).isEqualTo(listings.reversed().subList(0, 20));
    assertThat(JsonPath.<Map<String, Object>>read(first.body(), "$._links"))
        .containsOnlyKeys("self", "next", "curies");
    String next = JsonPath.read(first.body(), "$._links.next.href");
    UriComponents nextLink = UriComponentsBuilder.fromUriString(next).build();
    assertThat(nextLink.getPath()).isEqualTo(path);
    assertThat(nextLink.getQueryParams()).containsOnlyKeys("after");
    assertThat(nextLink.getQueryParams().getFirst("after")).matches("[A-Za-z0-9_-]+");

    Http.Response second = readAsHal(next);

    assertThat(second.code()).isEqualTo(200);
    assertThat(second.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(second.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(second.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(listingsOf(second)).containsExactly(listings.getFirst());
    assertThat(JsonPath.<String>read(second.body(), "$._links.self.href")).isEqualTo(next);
    assertThat(JsonPath.<Map<String, Object>>read(second.body(), "$._links"))
        .containsOnlyKeys("self", "prev", "curies");
    String prev = JsonPath.read(second.body(), "$._links.prev.href");
    UriComponents prevLink = UriComponentsBuilder.fromUriString(prev).build();
    assertThat(prevLink.getPath()).isEqualTo(path);
    assertThat(prevLink.getQueryParams()).containsOnlyKeys("before");
    Http.Response back = readAsHal(prev);
    assertThat(back.code()).isEqualTo(200);
    assertThat(listingsOf(back)).isEqualTo(listings.reversed().subList(0, 20));
    assertThat(JsonPath.<Map<String, Object>>read(back.body(), "$._links"))
        .containsOnlyKeys("self", "next", "curies");
    assertThat(JsonPath.<String>read(back.body(), "$._links.next.href")).isEqualTo(next);
  }

  /** The second page holds the oldest notification alone, until its listing is deleted. */
  @Test
  @Req("H-15")
  void linksNoPageThatHoldsOnlyTheNotificationOfADeletedListing() {
    String path = publishOneMoreThanAPage();
    Http.Response second = readAsHal(JsonPath.read(readAsHal(path).body(), "$._links.next.href"));
    String prev = JsonPath.read(second.body(), "$._links.prev.href");
    assertThat(listingsOf(second)).hasSize(1);
    published.delete(http, TestUsers.CAMILLE, listingsOf(second).getFirst());

    Http.Response back = readAsHal(prev);

    assertThat(back.code()).isEqualTo(200);
    assertThat(back.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(listingsOf(back)).hasSize(20);
    assertThat(JsonPath.<Map<String, Object>>read(back.body(), "$._links"))
        .containsOnlyKeys("self", "curies");
  }

  /** JMustache writes {@code =} as {@code &#x3D;} in an attribute value. */
  @Test
  @Req("H-15")
  void pageCarriesNextLinkWhenMoreNotificationsThanOnePage() {
    String path = publishOneMoreThanAPage();
    String next = JsonPath.read(readAsHal(path).body(), "$._links.next.href");

    Http.Response first = readAs(path, BROWSER_ACCEPT);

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
    String path = publishOneMoreThanAPage();
    String next = JsonPath.read(readAsHal(path).body(), "$._links.next.href");
    String prev = JsonPath.read(readAsHal(next).body(), "$._links.prev.href");

    Http.Response second = readAs(next, BROWSER_ACCEPT);

    assertThat(second.code()).isEqualTo(200);
    assertThat(second.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(second.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(second.body())
        .containsOnlyOnce(
            "<a rel=\"prev\" href=\"" + prev.replace("=", "&#x3D;") + "\">Page précédente</a>")
        .doesNotContain("rel=\"next\"");
  }

  /** RFC 5005, section 3: a paged feed links its next page. */
  @Test
  @Req("H-15")
  void feedCarriesNextLinkWhenMoreNotificationsThanOnePage() {
    String path = publishOneMoreThanAPage();
    String next = JsonPath.read(readAsHal(path).body(), "$._links.next.href");

    Http.Response first = readAs(path, MediaType.APPLICATION_ATOM_XML_VALUE);

    assertThat(first.code()).isEqualTo(200);
    assertThat(first.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_ATOM_XML)).isTrue();
    Element feed = AtomDocument.feed(first);
    assertThat(AtomDocument.links(feed, "next")).containsExactly("application/atom+xml " + next);
    assertThat(AtomDocument.links(feed, "previous")).isEmpty();
  }

  /** RFC 5005, section 3: a paged feed links its previous page. */
  @Test
  @Req("H-15")
  void feedCarriesPreviousLinkOnTheNextPage() {
    String path = publishOneMoreThanAPage();
    String next = JsonPath.read(readAsHal(path).body(), "$._links.next.href");
    String prev = JsonPath.read(readAsHal(next).body(), "$._links.prev.href");

    Http.Response second = readAs(next, MediaType.APPLICATION_ATOM_XML_VALUE);

    assertThat(second.code()).isEqualTo(200);
    assertThat(second.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_ATOM_XML)).isTrue();
    Element feed = AtomDocument.feed(second);
    assertThat(AtomDocument.links(feed, "previous"))
        .containsExactly("application/atom+xml " + prev);
    assertThat(AtomDocument.links(feed, "next")).isEmpty();
  }

  @ParameterizedTest(name = "{0} {1}")
  @MethodSource("forgedCursorQueries")
  @Req({"H-13", "H-15"})
  void returns400WhenCursorIsForged(String query, String accept) {
    String path =
        UriComponentsBuilder.fromPath(contract.path("notifications", owner.id()))
            .query(query)
            .encode()
            .toUriString();

    Http.Response refused =
        http.get(
            path, HttpHeaders.ACCEPT, accept, HttpHeaders.AUTHORIZATION, owner.account().basic());

    assertRefused(refused, accept, 400, "Requête incorrecte");
  }

  /** The Base64 text of "x y z" decodes into three parts, but holds no instant. */
  static Stream<Arguments> forgedCursorQueries() {
    return Stream.of(MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT)
        .flatMap(accept ->
            Stream.of(Arguments.of("after=%%%", accept), Arguments.of("before=eCB5IHo", accept)));
  }

  private static String notebook(int number) {
    return """
    {"title": "Carnet %02d",
     "description": "Un carnet de notes.",
     "condition": "good",
     "zone": "03",
     "delivery": "hand",
     "keywords": []}
    """
        .formatted(number);
  }

  private List<String> listingsOf(Http.Response page) {
    return JsonPath.read(page.body(), "$._embedded.item[*]._links.related.href");
  }

  /** The path of the collection of the owner, with one more notification than a page. */
  private String publishOneMoreThanAPage() {
    saved.create(http, contract, owner, NOTEBOOK_SEARCH);
    for (int number = 1; number <= LISTINGS; number++) {
      published.publish(http, contract, TestUsers.CAMILLE, notebook(number));
    }
    return contract.path("notifications", owner.id());
  }

  private Http.Response readAsHal(String path) {
    return readAs(path, HAL);
  }

  private Http.Response readAs(String path, String accept) {
    return http.get(
        path, HttpHeaders.ACCEPT, accept, HttpHeaders.AUTHORIZATION, owner.account().basic());
  }
}
