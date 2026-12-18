package fr.uca.dons.listing.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Pages;
import fr.uca.dons.support.PublishedListings;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestUsers;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponentsBuilder;

class KeywordTest extends FunctionalTest {

  /** One item of the list on the page: the link to the keyword, with the keyword as its text. */
  private static final Pattern PAGE_ITEM = Pattern.compile("<li><a href=\"([^\"]*)\">([^<]*)</a>");

  private final PublishedListings published = new PublishedListings();

  @Test
  @Req("F-04")
  void listsTheKeywordsOfTheLiveListingsInAlphabeticalOrder() {
    Http.Response response =
        http.get(contract.path("keywords"), HttpHeaders.ACCEPT, MediaTypes.HAL_JSON_VALUE);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(JsonPath.<String>read(response.body(), "$._links.self.href"))
        .isEqualTo(http.url(contract.path("keywords")));
    assertSortedKeywordsWithTheirLinks(
        JsonPath.read(response.body(), "$._embedded.item[*].slug"),
        JsonPath.read(response.body(), "$._embedded.item[*]._links.self.href"));
  }

  @Test
  @Req("F-04")
  void showsTheKeywordsOfTheLiveListingsInAlphabeticalOrderOnAPage() {
    Http.Response response =
        http.get(contract.path("keywords"), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(response.body()).containsOnlyOnce("<h1>Mots-clés</h1>");
    String main = Pages.main(response.body());
    assertSortedKeywordsWithTheirLinks(
        PAGE_ITEM.matcher(main).results().map(item -> item.group(2)).toList(),
        PAGE_ITEM.matcher(main).results().map(item -> item.group(1)).toList());
  }

  private void assertSortedKeywordsWithTheirLinks(List<String> keywords, List<String> links) {
    assertThat(keywords)
        .containsSubsequence(TestListings.LASTING_KEYWORDS)
        .doesNotContain(TestListings.DELETED_LISTING_KEYWORD)
        .doesNotHaveDuplicates()
        .isSortedAccordingTo(Comparator.naturalOrder());
    assertThat(links)
        .containsExactlyElementsOf(
            keywords.stream().map(slug -> http.url(contract.path("keyword", slug))).toList());
  }

  @Test
  @Req("F-04")
  void returnsAKeywordWithItsCollectionAndItsListingsLink() {
    String slug = TestListings.LASTING_KEYWORDS.getFirst();
    String filtered = listingsWith(slug);

    Http.Response response =
        http.get(contract.path("keyword", slug), HttpHeaders.ACCEPT, MediaTypes.HAL_JSON_VALUE);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$"))
        .containsOnlyKeys("slug", "_links");
    assertThat(JsonPath.<String>read(response.body(), "$.slug")).isEqualTo(slug);
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$._links"))
        .containsOnlyKeys("self", "collection", "dons:listings", "curies");
    assertThat(JsonPath.<String>read(response.body(), "$._links.self.href"))
        .isEqualTo(http.url(contract.path("keyword", slug)));
    assertThat(JsonPath.<String>read(response.body(), "$._links.collection.href"))
        .isEqualTo(http.url(contract.path("keywords")));
    String listings = JsonPath.read(response.body(), "$._links['dons:listings'].href");
    assertThat(listings).isEqualTo(filtered);

    Http.Response page = http.get(listings, HttpHeaders.ACCEPT, MediaTypes.HAL_JSON_VALUE);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(JsonPath.<String>read(page.body(), "$._links.self.href")).isEqualTo(filtered);
    assertThat(JsonPath.<List<List<String>>>read(page.body(), "$._embedded.item[*].keywords"))
        .isNotEmpty()
        .allSatisfy(keywords -> assertThat(keywords).contains(slug));
  }

  private String listingsWith(String slug) {
    return UriComponentsBuilder.fromUriString(http.url(contract.path("listings")))
        .queryParam("keyword", slug)
        .toUriString();
  }

  @Test
  @Req("H-07")
  void returnsAnotherTagAfterAPublicationWithANewKeyword() {
    Http.Response before =
        http.get(contract.path("keywords"), HttpHeaders.ACCEPT, MediaTypes.HAL_JSON_VALUE);
    String tag = before.header(HttpHeaders.ETAG);
    assertThat(tag).startsWith("\"0-");
    assertThat(JsonPath.<List<String>>read(before.body(), "$._embedded.item[*].slug"))
        .doesNotContain("armoire");

    Http.Response created =
        http.send(
            HttpMethod.POST,
            contract.path("listings"),
            """
            {"title": "Armoire en pin",
             "description": "Une armoire à deux portes.",
             "condition": "good",
             "zone": "63",
             "delivery": "hand",
             "keywords": ["armoire"]}
            """,
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());
    assertThat(created.code()).isEqualTo(201);
    published.add(created.header(HttpHeaders.LOCATION));

    Http.Response after =
        http.get(
            contract.path("keywords"),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.IF_NONE_MATCH,
            tag);

    assertThat(after.code()).isEqualTo(200);
    assertThat(after.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(after.header(HttpHeaders.ETAG)).startsWith("\"0-").isNotEqualTo(tag);
    assertThat(JsonPath.<List<String>>read(after.body(), "$._embedded.item[*].slug"))
        .contains("armoire");
  }

  @AfterEach
  void deleteThePublishedListings() {
    published.deleteAll(http, TestUsers.CAMILLE);
  }

  /** {@link TestListings#DELETED_LISTING_KEYWORD} is carried by a deleted listing only. */
  @Test
  @Req({"H-11", "H-13"})
  void returns404WhenNoLiveListingCarriesTheKeyword() {
    String path = contract.path("keyword", TestListings.DELETED_LISTING_KEYWORD);

    Http.Response api = http.get(path);
    Http.Response browser = http.get(path, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(api.code()).isEqualTo(404);
    assertThat(api.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON)).isTrue();
    assertThat(api.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(api.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(JsonPath.<Integer>read(api.body(), "$.status")).isEqualTo(404);
    assertThat(JsonPath.<String>read(api.body(), "$.title")).isEqualTo("Non trouvé");

    assertThat(browser.code()).isEqualTo(404);
    assertThat(browser.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(browser.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(browser.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(browser.body()).contains("<h1>Non trouvé</h1>");
  }

  /** A cursor outside the slug rule, or two cursors, is no position in the list. */
  @ParameterizedTest(name = "{0}")
  @ValueSource(strings = {"after=Velo", "before=a_b", "after=pin&before=velo"})
  @Req("H-13")
  void returns400WhenTheCursorQueryIsMalformed(String query) {
    String page =
        UriComponentsBuilder.fromPath(contract.path("keywords"))
            .query(query)
            .encode()
            .toUriString();

    Http.Response api = http.get(page, HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
    Http.Response browser = http.get(page, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(api.code()).isEqualTo(400);
    assertThat(api.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON)).isTrue();
    assertThat(api.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(api.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(JsonPath.<Integer>read(api.body(), "$.status")).isEqualTo(400);
    assertThat(JsonPath.<String>read(api.body(), "$.title")).isEqualTo("Requête incorrecte");

    assertThat(browser.code()).isEqualTo(400);
    assertThat(browser.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(browser.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(browser.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(browser.body()).contains("<h1>Requête incorrecte</h1>");
  }

  @Test
  @Req("F-04")
  void returnsThePageOfAKeywordForABrowser() {
    String slug = TestListings.LASTING_KEYWORDS.getFirst();

    Http.Response response =
        http.get(contract.path("keyword", slug), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(response.body())
        .containsOnlyOnce("<h1>" + slug + "</h1>")
        .contains(
            linkToTheListingsWith(slug),
            "<a rel=\"collection\" href=\""
                + http.url(contract.path("keywords"))
                + "\">Mots-clés</a>",
            "<link rel=\"alternate\" type=\"application/hal+json\" href=\""
                + http.url(contract.path("keyword", slug))
                + "\">");
  }

  @Test
  void holdsTheLinkToTheListingsAsTheOnlyAction() {
    String slug = TestListings.LASTING_KEYWORDS.getFirst();

    Http.Response page =
        http.get(contract.path("keyword", slug), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(Pages.actions(page.body()))
        .containsExactly("<p>" + linkToTheListingsWith(slug) + "</p>");
  }

  /** JMustache writes {@code =} as {@code &#x3D;} in an attribute value. */
  private String linkToTheListingsWith(String slug) {
    return "<a href=\""
        + listingsWith(slug).replace("=", "&#x3D;")
        + "\">Voir les annonces correspondantes</a>";
  }
}
