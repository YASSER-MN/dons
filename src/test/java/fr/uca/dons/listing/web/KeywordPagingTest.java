package fr.uca.dons.listing.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.PublishedListings;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestUsers;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Two listings with ten new keywords each, beside the keywords of the live fixture listings, make
 * more than one page of 20. Other tests write keywords into the shared database, so these tests
 * assert the order, the size and the edges of each page, never which fixture keyword sits where.
 */
class KeywordPagingTest extends FunctionalTest {

  private static final String HAL = MediaTypes.HAL_JSON_VALUE;

  private final PublishedListings published = new PublishedListings();

  @BeforeEach
  void publishTwentyNewKeywords() {
    publishWithKeywords("paging-a");
    publishWithKeywords("paging-b");
  }

  @AfterEach
  void deleteThePublishedListings() {
    published.deleteAll(http, TestUsers.CAMILLE);
  }

  @Test
  @Req("H-15")
  void givesNextLinkWhenMoreKeywordsThanOnePage() {
    Http.Response first = http.get(contract.path("keywords"), HttpHeaders.ACCEPT, HAL);

    assertThat(first.code()).isEqualTo(200);
    assertThat(first.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(first.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    List<String> slugs = JsonPath.read(first.body(), "$._embedded.item[*].slug");
    assertThat(slugs).hasSize(20).isSorted().doesNotHaveDuplicates();
    assertThat(JsonPath.<Map<String, Object>>read(first.body(), "$._links"))
        .containsOnlyKeys("self", "next");
    assertThat(JsonPath.<String>read(first.body(), "$._links.next.href"))
        .isEqualTo(pageOf("after", slugs.getLast()));
  }

  @Test
  @Req("H-15")
  void givesPrevLinkOnTheNextPage() {
    Http.Response first = http.get(contract.path("keywords"), HttpHeaders.ACCEPT, HAL);
    List<String> firstSlugs = JsonPath.read(first.body(), "$._embedded.item[*].slug");
    String next = JsonPath.read(first.body(), "$._links.next.href");
    assertThat(next).isEqualTo(pageOf("after", firstSlugs.getLast()));

    Http.Response second = http.get(next, HttpHeaders.ACCEPT, HAL);

    assertThat(second.code()).isEqualTo(200);
    assertThat(second.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(second.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    List<String> secondSlugs = JsonPath.read(second.body(), "$._embedded.item[*].slug");
    assertThat(secondSlugs).isNotEmpty().isSorted().doesNotHaveDuplicates();
    assertThat(secondSlugs.getFirst()).isGreaterThan(firstSlugs.getLast());
    assertThat(JsonPath.<Map<String, Object>>read(second.body(), "$._links"))
        .containsKeys("self", "prev");
    assertThat(JsonPath.<String>read(second.body(), "$._links.self.href")).isEqualTo(next);
    String prev = JsonPath.read(second.body(), "$._links.prev.href");
    assertThat(prev).isEqualTo(pageOf("before", secondSlugs.getFirst()));
    Http.Response back = http.get(prev, HttpHeaders.ACCEPT, HAL);
    assertThat(back.code()).isEqualTo(200);
    assertThat(JsonPath.<List<String>>read(back.body(), "$._embedded.item[*].slug"))
        .isEqualTo(firstSlugs);
  }

  /** A cache that holds page 1 must not answer 304 for page 2 with it. */
  @Test
  @Req("H-07")
  void returnsAnotherWeakTagOnTheNextPage() {
    Http.Response first = http.get(contract.path("keywords"), HttpHeaders.ACCEPT, HAL);
    String tag = first.header(HttpHeaders.ETAG);
    assertThat(tag).startsWith("W/\"0-");

    Http.Response second =
        http.get(
            pageOf("after", "paging-b06"), HttpHeaders.ACCEPT, HAL, HttpHeaders.IF_NONE_MATCH, tag);

    assertThat(second.code()).isEqualTo(200);
    assertThat(second.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(second.header(HttpHeaders.ETAG)).startsWith("W/\"0-").isNotEqualTo(tag);
    assertThat(JsonPath.<List<String>>read(second.body(), "$._embedded.item[*].slug"))
        .startsWith("paging-b07");
  }

  /** JMustache writes {@code =} as {@code &#x3D;} in an attribute value. */
  @Test
  @Req("H-15")
  void pageCarriesNextLinkWhenMoreKeywordsThanOnePage() {
    Http.Response firstAsHal = http.get(contract.path("keywords"), HttpHeaders.ACCEPT, HAL);
    List<String> firstSlugs = JsonPath.read(firstAsHal.body(), "$._embedded.item[*].slug");
    String next = pageOf("after", firstSlugs.getLast());

    Http.Response first = http.get(contract.path("keywords"), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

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
    String prev = pageOf("before", "paging-b07");

    Http.Response second =
        http.get(pageOf("after", "paging-b06"), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(second.code()).isEqualTo(200);
    assertThat(second.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(second.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(second.body())
        .containsOnlyOnce(
            "<a rel=\"prev\" href=\"" + prev.replace("=", "&#x3D;") + "\">Page précédente</a>");
  }

  private String pageOf(String cursor, String keyword) {
    return UriComponentsBuilder.fromUriString(http.url(contract.path("keywords")))
        .queryParam(cursor, keyword)
        .toUriString();
  }

  private void publishWithKeywords(String prefix) {
    String keywords =
        String.join(
            ", ",
            IntStream.rangeClosed(1, 10)
                .mapToObj(number -> "\"%s%02d\"".formatted(prefix, number))
                .toList());
    Http.Response created =
        http.send(
            HttpMethod.POST,
            contract.path("listings"),
            """
            {"title": "Lot de fournitures",
             "description": "Un lot rangé par thème.",
             "condition": "good",
             "zone": "63",
             "delivery": "hand",
             "keywords": [%s]}
            """
                .formatted(keywords),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            HAL,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());
    assertThat(created.code()).isEqualTo(201);
    published.add(created.header(HttpHeaders.LOCATION));
  }
}
