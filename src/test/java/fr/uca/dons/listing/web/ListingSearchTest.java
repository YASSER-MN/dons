package fr.uca.dons.listing.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Pages;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestUsers;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.util.StringUtils;
import org.springframework.web.util.HtmlUtils;
import org.springframework.web.util.UriComponentsBuilder;

class ListingSearchTest extends FunctionalTest {

  private static final Pattern ITEM_LINK =
      Pattern.compile("<h2><a rel=\"item\" href=\"([^\"]*)\">");
  private static final Pattern CREATE_FORM_LINK =
      Pattern.compile("<a rel=\"create-form\"[^>]*>[^<]*</a>");
  private static final Pattern SAVE_FORM_LINK =
      Pattern.compile("<a href=\"([^\"]*)\">Enregistrer une recherche</a>");
  private static final Pattern RESULT = Pattern.compile("<li>\n<h2>.*?</li>", Pattern.DOTALL);
  private static final Pattern FACTS =
      Pattern.compile(
          "<p class=\"meta\">[^<]+ <span aria-hidden=\"true\">&middot;</span> [^<]+"
              + " <span aria-hidden=\"true\">&middot;</span> Publiée le"
              + " <time datetime=\"[^\"]+\">[^<]+</time></p>");

  /** An anonymous user has no template on the collection, so a wildcard resolves to HAL. */
  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"*/*", "application/hal+json", "application/json"})
  @Req({"F-03", "T-08"})
  void returnsHalWithAnEmbeddedItemForEachListingOfThePage(String accept) {
    MediaType expected =
        "application/json".equals(accept) ? MediaType.APPLICATION_JSON : MediaTypes.HAL_JSON;

    Http.Response response =
        accept == null ? http.get(listings()) : http.get(listings(), HttpHeaders.ACCEPT, accept);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(expected)).isTrue();
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$"))
        .containsOnlyKeys("_embedded", "_links");
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$._embedded"))
        .containsOnlyKeys("item");
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$._links"))
        .containsKey("self")
        .doesNotContainKey("curies");
    assertThat(JsonPath.<String>read(response.body(), "$._links.self.href"))
        .isEqualTo(http.url(listings()));
    List<Map<String, Object>> items = JsonPath.read(response.body(), "$._embedded.item");
    assertThat(items).isNotEmpty();
    assertThat(items)
        .allSatisfy(item ->
            assertThat(item)
                .containsKeys("title", "zone", "publishedAt", "given", "_links")
                .doesNotContainKey("_templates"));
    assertThat(JsonPath.<List<String>>read(response.body(), "$._embedded.item[*]._links.self.href"))
        .hasSameSizeAs(items)
        .containsSubsequence(
            http.url(contract.path("listing", TestListings.TIE_HIGHER_ID)),
            http.url(contract.path("listing", TestListings.TIE_LOWER_ID)));
  }

  @ParameterizedTest
  @ValueSource(strings = {"application/hal+json", "application/json"})
  @Req({"F-03", "T-09"})
  void returnsTheSearchTemplateOnAPageOfTheCollection(String accept) {
    Http.Response response = http.get(filtered().toUriString(), HttpHeaders.ACCEPT, accept);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.parseMediaType(accept)))
        .isTrue();
    assertThat(JsonPath.<Boolean>read(response.body(), "$._links.search.templated")).isTrue();
    Link search = Link.of(JsonPath.<String>read(response.body(), "$._links.search.href"));
    assertThat(search.getHref()).endsWith("{?q,zone,keyword*,condition,delivery}");
    assertThat(search.expand().getHref()).isEqualTo(http.url(listings()));
  }

  @Test
  @Req({"F-03", "T-07"})
  void returnsThePageWithTheResultsForABrowser() {
    Http.Response response = http.get(listings(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(response.header(HttpHeaders.ETAG)).startsWith("W/\"");
    assertThat(response.headerValues(HttpHeaders.LINK))
        .anySatisfy(link ->
            assertThat(link)
                .contains(
                    "<" + http.url(listings()) + ">",
                    "rel=\"alternate\"",
                    "type=\"application/hal+json\""));
    assertThat(response.body())
        .contains("<html lang=\"fr\">", "<h1>Annonces</h1>")
        .containsOnlyOnce("<h1>")
        .contains(
            "<link rel=\"alternate\" type=\"application/hal+json\" href=\""
                + http.url(listings())
                + "\">")
        .containsSubsequence(
            "<h2><a rel=\"item\" href=\""
                + http.url(contract.path("listing", TestListings.TIE_HIGHER_ID))
                + "\">Table de jardin</a></h2>",
            "<p class=\"meta\">Cantal (15) <span aria-hidden=\"true\">&middot;</span> Bon état"
                + " <span aria-hidden=\"true\">&middot;</span> Publiée le"
                + " <time datetime=\"2026-06-01T09:00:00Z\">1 juin 2026</time></p>",
            "<h2><a rel=\"item\" href=\""
                + http.url(contract.path("listing", TestListings.TIE_LOWER_ID))
                + "\">Chaise de jardin</a></h2>",
            "<p class=\"meta\">Cantal (15) <span aria-hidden=\"true\">&middot;</span> État correct ")
        .containsSubsequence(
            "<h2><a rel=\"item\" href=\""
                + http.url(contract.path("listing", TestListings.LAMP_ID))
                + "\">Lampe de bureau</a></h2>",
            "<p class=\"meta\">Allier (03) <span aria-hidden=\"true\">&middot;</span> Très bon état"
                + " <span aria-hidden=\"true\">&middot;</span> Publiée le"
                + " <time datetime=\"2026-02-10T08:00:00Z\">10 février 2026</time></p>",
            "<p class=\"status\">Donné</p>");
  }

  @Test
  @Req("F-02")
  void showsOneLineOfFactsForEachResult() {
    Http.Response page = http.get(listings(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(results(page))
        .isNotEmpty()
        .allSatisfy(result -> assertThat(FACTS.matcher(result).results()).as(result).hasSize(1));
  }

  @Test
  @Req("F-13")
  void marksAGivenResult() {
    Http.Response page = http.get(listings(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(result(page, TestListings.LAMP_ID))
        .containsOnlyOnce("<p class=\"status\">Donné</p>");
    assertThat(result(page, TestListings.TIE_HIGHER_ID))
        .doesNotContain("class=\"status\"", "Donné");
  }

  @Test
  void groupsTheActionsOfASignedInUser() {
    Http.Response page =
        http.get(
            listings(),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(Pages.actions(page.body()))
        .containsExactly(
            "<p><a rel=\"create-form\" href=\""
                + http.url(contract.path("listing-create-form"))
                + "\">Publier une annonce</a></p>",
            "<p><a href=\""
                + http.url(contract.path("search-create-form", TestUsers.CAMILLE_ID))
                + "\">Enregistrer une recherche</a></p>");
  }

  @Test
  void holdsNoActionBlockForAVisitor() {
    Http.Response page = http.get(listings(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.body()).contains("<h1>").doesNotContain(Pages.ACTIONS_START);
  }

  @Test
  @Req({"F-04", "T-07"})
  void holdsTheSearchFormWithTheCurrentValues() {
    String search =
        UriComponentsBuilder.fromPath(listings())
            .queryParam("q", "jardin")
            .queryParam("zone", "15")
            .queryParam("condition", "good")
            .queryParam("delivery", "shipping")
            .queryParam("keyword", "jardin,metal")
            .toUriString();

    Http.Response response = http.get(search, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.body())
        .contains("<form method=\"get\" action=\"" + http.url(listings()) + "\">")
        .contains("<input id=\"q\" name=\"q\" value=\"jardin\" maxlength=\"100\">")
        .contains("<option value=\"\">Toutes</option>")
        .contains("<option value=\"15\" selected>Cantal (15)</option>")
        .contains("<option value=\"03\">Allier (03)</option>")
        .contains("<option value=\"good\" selected>Bon état</option>")
        .contains("<option value=\"shipping\" selected>")
        .contains("<input id=\"keyword\" name=\"keyword\" value=\"jardin metal\">")
        .contains(
            "<h2><a rel=\"item\" href=\""
                + http.url(contract.path("listing", TestListings.TIE_HIGHER_ID))
                + "\">Table de jardin</a></h2>")
        .doesNotContain("Chaise de jardin", "_csrf");
  }

  @Test
  @Req("T-09")
  void marksEachResultWithTheItemRelation() {
    Http.Response response = http.get(listings(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(items(response, BROWSER_ACCEPT))
        .hasSize(StringUtils.countOccurrencesOf(response.body(), "<h2>"))
        .contains(http.url(contract.path("listing", TestListings.TIE_HIGHER_ID)));
  }

  /** The fixture rows hold more live listings than one page, so a second page exists. */
  @ParameterizedTest
  @ValueSource(strings = {"application/hal+json", BROWSER_ACCEPT})
  @Req({"H-15", "F-05"})
  void returnsNextAndPrevLinksThatTheClientFollows(String accept) {
    Http.Response first = http.get(listings(), HttpHeaders.ACCEPT, accept);
    assertThat(first.code()).isEqualTo(200);
    assertThat(link(first, accept, "prev")).isNull();
    List<String> firstItems = items(first, accept);
    assertThat(firstItems).hasSize(20);
    String next = link(first, accept, "next");
    assertThat(next).isNotNull();

    Http.Response second = http.get(next, HttpHeaders.ACCEPT, accept);

    assertThat(second.code()).isEqualTo(200);
    assertThat(items(second, accept)).isNotEmpty().doesNotContainAnyElementsOf(firstItems);
    String prev = link(second, accept, "prev");
    assertThat(prev).isNotNull();
    Http.Response back = http.get(prev, HttpHeaders.ACCEPT, accept);
    assertThat(back.code()).isEqualTo(200);
    assertThat(items(back, accept)).isEqualTo(firstItems);
  }

  /**
   * The page after the newest old listing has the older ones and a page before it. That page has
   * the newest old listing at its end and links back.
   */
  @Test
  @Req({"H-15", "F-04"})
  void keepsTheFiltersInTheNextAndPrevLinks() {
    String hal = MediaTypes.HAL_JSON_VALUE;
    Http.Response page =
        http.get(
            filtered().queryParam("after", TestListings.OLD_NEWEST_ID).toUriString(),
            HttpHeaders.ACCEPT,
            hal);
    assertThat(page.code()).isEqualTo(200);
    String expectedPrev = filtered().queryParam("before", TestListings.OLD_SECOND_ID).toUriString();
    assertThat(link(page, hal, "prev")).isEqualTo(expectedPrev);

    Http.Response before = http.get(link(page, hal, "prev"), HttpHeaders.ACCEPT, hal);

    assertThat(before.code()).isEqualTo(200);
    String expectedNext = filtered().queryParam("after", TestListings.OLD_NEWEST_ID).toUriString();
    assertThat(link(before, hal, "next")).isEqualTo(expectedNext);
  }

  static Stream<Arguments> queriesThatBreakARule() {
    return Stream.of(
        arguments("zone outside its list", List.of("zone", "99")),
        arguments("condition outside its list", List.of("condition", "broken")),
        arguments("delivery outside its list", List.of("delivery", "drone")),
        arguments("keyword outside the slug rule", List.of("keyword", "jardin!")),
        arguments("eleven keywords", elevenKeywords()),
        arguments(
            "one keyword eleven times",
            Collections.nCopies(11, List.of("keyword", "jardin")).stream()
                .flatMap(List::stream)
                .toList()),
        arguments("zone twice", List.of("zone", "15", "zone", "63")),
        arguments(
            "both cursors",
            List.of("after", TestListings.OLD_NEWEST_ID, "before", TestListings.OLD_SECOND_ID)),
        arguments("cursor of no listing", List.of("after", TestListings.NO_SUCH_ID)),
        arguments(
            "cursor in upper case",
            List.of("after", TestListings.OLD_NEWEST_ID.toUpperCase(Locale.ROOT))),
        arguments("cursor that is no id", List.of("before", "first")),
        arguments("text of 101 characters", List.of("q", "a".repeat(101))));
  }

  private static List<String> elevenKeywords() {
    List<String> pairs = new ArrayList<>();
    for (int i = 0; i < 11; i++) {
      pairs.addAll(List.of("keyword", "k" + i));
    }
    return pairs;
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("queriesThatBreakARule")
  @Req({"H-13", "F-04"})
  void returns400InBothFormatsWhenAParameterBreaksARule(String rule, List<String> pairs) {
    UriComponentsBuilder search = UriComponentsBuilder.fromPath(listings());
    for (int i = 0; i < pairs.size(); i += 2) {
      search.queryParam(pairs.get(i), pairs.get(i + 1));
    }

    Http.Response api =
        http.get(search.toUriString(), HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
    Http.Response browser = http.get(search.toUriString(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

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

  /** A listing deleted after a page was read must not break the next link of that page. */
  @Test
  @Req("H-15")
  void returnsThePageAfterACursorOfADeletedListing() {
    String hal = MediaTypes.HAL_JSON_VALUE;
    String search =
        UriComponentsBuilder.fromUriString(http.url(listings()))
            .queryParam("after", TestListings.DELETED_ID)
            .toUriString();

    Http.Response page = http.get(search, HttpHeaders.ACCEPT, hal);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(link(page, hal, "self")).isEqualTo(search);
  }

  @Test
  @Req({"H-15", "F-04"})
  void leavesAnUnknownParameterOutOfTheLinks() {
    String hal = MediaTypes.HAL_JSON_VALUE;
    String search =
        filtered()
            .queryParam("after", TestListings.OLD_NEWEST_ID)
            .queryParam("sort", "price")
            .toUriString();

    Http.Response page = http.get(search, HttpHeaders.ACCEPT, hal);

    assertThat(page.code()).isEqualTo(200);
    assertThat(link(page, hal, "self"))
        .isEqualTo(filtered().queryParam("after", TestListings.OLD_NEWEST_ID).toUriString());
    assertThat(link(page, hal, "prev"))
        .isEqualTo(filtered().queryParam("before", TestListings.OLD_SECOND_ID).toUriString());
  }

  /**
   * A page of old listings that no test writes, so its tag stays the same between the reads. The
   * HTML page names two alternates, the API and the feed; the API names the page; the feed names
   * the page and the API. The contract gives the HTML page and the feed a weak tag, the API a
   * strong one.
   */
  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        BROWSER_ACCEPT + "|2|W/\"0-",
        "application/hal+json|1|\"0-",
        "application/atom+xml|2|W/\"0-"
      })
  @Req({"H-07", "H-08"})
  void returns304WithEtagCacheControlAndVaryWhenTagIsCurrent(
      String accept, int alternates, String tagStart) {
    String search = filtered().queryParam("after", TestListings.OLD_NEWEST_ID).toUriString();
    Http.Response first = http.get(search, HttpHeaders.ACCEPT, accept);
    String tag = first.header(HttpHeaders.ETAG);

    Http.Response second =
        http.get(search, HttpHeaders.ACCEPT, accept, HttpHeaders.IF_NONE_MATCH, tag);

    assertThat(first.code()).isEqualTo(200);
    assertThat(tag).startsWith(tagStart);
    assertThat(first.headerValues(HttpHeaders.LAST_MODIFIED)).isEmpty();
    assertThat(second.code()).isEqualTo(304);
    assertThat(second.body()).isEmpty();
    assertThat(second.headerValues(HttpHeaders.ETAG)).containsExactly(tag);
    assertThat(second.headerValues(HttpHeaders.LAST_MODIFIED)).isEmpty();
    assertThat(second.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("public, max-age=30, s-maxage=60, stale-while-revalidate=30");
    assertThat(second.headerValues(HttpHeaders.VARY)).containsExactly(Http.VARY);
    assertThat(second.headerValues(HttpHeaders.CONTENT_LANGUAGE)).containsExactly("fr");
    assertThat(second.headerValues(HttpHeaders.LINK))
        .isEqualTo(first.headerValues(HttpHeaders.LINK))
        .hasSize(alternates);
  }

  static Stream<Arguments> audiences() {
    return Stream.of(
        arguments("none", "public, max-age=30, s-maxage=60, stale-while-revalidate=30"),
        arguments("basic", "private, no-cache"),
        arguments("cookie", "private, no-cache"));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("audiences")
  @Req({"H-07", "H-10"})
  void returnsTheCachePolicyOfEachAudience(String credentials, String policy) {
    List<String> headers = new ArrayList<>(List.of(HttpHeaders.ACCEPT, BROWSER_ACCEPT));
    switch (credentials) {
      case "basic" -> headers.addAll(List.of(HttpHeaders.AUTHORIZATION, TestUsers.CAMILLE.basic()));
      case "cookie" ->
          headers.addAll(
              List.of(
                  HttpHeaders.COOKIE,
                  TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE))));
      default -> {}
    }

    Http.Response response = http.get(listings(), headers.toArray(String[]::new));

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly(policy);
    assertThat(response.headerValues(HttpHeaders.VARY)).containsExactly(Http.VARY);
    assertThat(response.body()).contains("<ol");
  }

  @ParameterizedTest(name = "{0}")
  @ValueSource(strings = {"none", "basic", "cookie"})
  @Req({"F-01", "H-10"})
  void showsTheCreateFormLinkToAnAuthenticatedBrowser(String credentials) {
    List<String> headers = new ArrayList<>(List.of(HttpHeaders.ACCEPT, BROWSER_ACCEPT));
    switch (credentials) {
      case "basic" -> headers.addAll(List.of(HttpHeaders.AUTHORIZATION, TestUsers.CAMILLE.basic()));
      case "cookie" ->
          headers.addAll(
              List.of(
                  HttpHeaders.COOKIE,
                  TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE))));
      default -> {}
    }
    List<String> expected =
        credentials.equals("none")
            ? List.of()
            : List.of(
                "<a rel=\"create-form\" href=\""
                    + http.url(contract.path("listing-create-form"))
                    + "\">Publier une annonce</a>");

    Http.Response response = http.get(listings(), headers.toArray(String[]::new));

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(CREATE_FORM_LINK.matcher(response.body()).results().map(MatchResult::group).toList())
        .isEqualTo(expected);
  }

  @Test
  @Req("F-06")
  void linksSaveFormWithQueryWhenAuthenticated() {
    String authCookie = TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE));
    String searched =
        UriComponentsBuilder.fromPath(listings())
            .queryParam("q", "vélo")
            .queryParam("zone", "63")
            .queryParam("keyword", "velo enfant")
            .build()
            .toUriString();

    Http.Response page =
        http.get(searched, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, authCookie);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    String expected =
        UriComponentsBuilder.fromUriString(
                http.url(contract.path("search-create-form", TestUsers.CAMILLE_ID)))
            .queryParam("q", "vélo")
            .queryParam("zone", "63")
            .queryParam("keyword", "velo", "enfant")
            .encode()
            .toUriString();
    assertThat(
            SAVE_FORM_LINK
                .matcher(page.body())
                .results()
                .map(found -> HtmlUtils.htmlUnescape(found.group(1)))
                .toList())
        .containsExactly(expected);
  }

  @Test
  void hasNoSaveLinkWhenAnonymous() {
    Http.Response page =
        http.get(
            UriComponentsBuilder.fromPath(listings()).queryParam("q", "vélo").build().toUriString(),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.body()).contains("<h1>").doesNotContain("Enregistrer une recherche");
  }

  /**
   * Beside the feed, the page names one API representation: the one that this user would get,
   * HAL-FORMS with a template.
   */
  @ParameterizedTest
  @CsvSource({"none, application/hal+json", "basic, application/prs.hal-forms+json"})
  @Req({"T-08", "H-05", "H-10"})
  void namesTheApiRepresentationOfThisUserInTheAlternateOfThePage(String credentials, String type) {
    Http.Response page =
        credentials.equals("basic")
            ? http.get(
                listings(),
                HttpHeaders.ACCEPT,
                BROWSER_ACCEPT,
                HttpHeaders.AUTHORIZATION,
                TestUsers.CAMILLE.basic())
            : http.get(listings(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.LINK))
        .filteredOn(link -> !link.contains("type=\"application/atom+xml\""))
        .singleElement()
        .satisfies(link ->
            assertThat(link)
                .contains(
                    "<" + http.url(listings()) + ">",
                    "rel=\"alternate\"",
                    "type=\"" + type + "\""));
    assertThat(page.body())
        .containsOnlyOnce(
            "<link rel=\"alternate\" type=\"" + type + "\" href=\"" + http.url(listings()) + "\">");
    assertThat(
            page.body()
                .split(
                    "<link rel=\"alternate\" type=\"application/(hal\\+json|prs\\.hal-forms\\+json)\"",
                    -1))
        .hasSize(2);
  }

  /** A 406 names the representations of the mapping, so HAL-FORMS and the Atom feed too. */
  @Test
  @Req("H-05")
  void returns406WithOneLinkAlternateForEachRepresentationWhenAcceptIsXml() {
    Http.Response response =
        http.get(listings(), HttpHeaders.ACCEPT, MediaType.APPLICATION_XML_VALUE);

    assertThat(response.code()).isEqualTo(406);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(JsonPath.<Integer>read(response.body(), "$.status")).isEqualTo(406);
    List<String> links = response.headerValues(HttpHeaders.LINK);
    List<String> types =
        List.of(
            "text/html",
            "application/prs.hal-forms+json",
            "application/hal+json",
            "application/json",
            "application/atom+xml");
    assertThat(links).hasSize(types.size());
    for (String type : types) {
      assertThat(links)
          .anySatisfy(link ->
              assertThat(link)
                  .contains(
                      "<" + http.url(listings()) + ">",
                      "rel=\"alternate\"",
                      "type=\"" + type + "\""));
    }
  }

  @Test
  @Req("T-10")
  void returnsThePageInEnglishWhenAcceptLanguageIsEnglish() {
    Http.Response response =
        http.get(
            filtered().queryParam("after", TestListings.OLD_NEWEST_ID).toUriString(),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.ACCEPT_LANGUAGE,
            "en");

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.headerValues(HttpHeaders.CONTENT_LANGUAGE)).containsExactly("en");
    assertThat(response.body())
        .contains(
            "<html lang=\"en\">",
            "<h1>Listings</h1>",
            "<option value=\"\">Any</option>",
            "<button type=\"submit\">Search</button>",
            ">Previous page</a>")
        .doesNotContain("Annonces", "Page précédente", "Rechercher");
  }

  @ParameterizedTest
  @CsvSource({
    "fr, Aucune annonce ne correspond à cette recherche.",
    "en, No listing matches this search."
  })
  @Req({"F-03", "T-07"})
  void saysSoOnThePageWhenNoListingMatches(String language, String sentence) {
    String search =
        UriComponentsBuilder.fromPath(listings()).queryParam("q", "zzzzzz").toUriString();

    Http.Response response =
        http.get(search, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.ACCEPT_LANGUAGE, language);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.headerValues(HttpHeaders.CONTENT_LANGUAGE)).containsExactly(language);
    assertThat(Pages.main(response.body()))
        .contains("<p>" + sentence + "</p>")
        .doesNotContain("<li>");
  }

  @Test
  void writesTheResultsAsAnOrderedListWithItsRole() {
    Http.Response response = http.get(filtered().toUriString(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.body())
        .containsOnlyOnce("<ol role=\"list\">")
        .containsOnlyOnce("<ol")
        .containsOnlyOnce("</ol>");
  }

  @Test
  void writesNoListWhenNothingMatches() {
    Http.Response response =
        http.get(
            UriComponentsBuilder.fromPath(listings()).queryParam("q", "zzzzzz").toUriString(),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.body()).doesNotContain("<ol").doesNotContain("</ol>");
  }

  @ParameterizedTest
  @ValueSource(strings = {BROWSER_ACCEPT, "application/hal+json"})
  @Req("T-04")
  void setsNoCookieOnAnonymousGet(String accept) {
    Http.Response response = http.get(listings(), HttpHeaders.ACCEPT, accept);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.headerValues(HttpHeaders.SET_COOKIE)).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {BROWSER_ACCEPT, "application/hal+json", "application/json"})
  @Req("H-07")
  void returnsHeadersOfGetAndNoBodyOnHead(String accept) {
    Http.Response get = http.get(listings(), HttpHeaders.ACCEPT, accept);
    Http.Response head = http.head(listings(), HttpHeaders.ACCEPT, accept);

    assertThat(head.code()).isEqualTo(200);
    assertThat(head.body()).isEmpty();
    for (String name :
        List.of(
            HttpHeaders.CONTENT_TYPE,
            HttpHeaders.ETAG,
            HttpHeaders.CACHE_CONTROL,
            HttpHeaders.CONTENT_LANGUAGE,
            HttpHeaders.LINK,
            HttpHeaders.VARY)) {
      assertThat(head.headerValues(name)).as(name).isNotEmpty().isEqualTo(get.headerValues(name));
    }
  }

  @Test
  @Req("S-03")
  void escapesTheTitleInTheResults() {
    Http.Response page =
        http.get(
            UriComponentsBuilder.fromPath(listings()).queryParam("q", "chaises").toUriString(),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.body())
        .contains(">Table &lt;script&gt;alert(1)&lt;/script&gt; &amp; chaises</a></h2>")
        .doesNotContain("<script>alert(1)");
  }

  /**
   * A template with no {@code target} acts on the URL of the document; a filtered page has its
   * query in that URL, so the template names the collection.
   */
  @Test
  @Req({"F-01", "T-09", "H-10"})
  void returnsTheCreateTemplateToAnAuthenticatedUser() {
    Http.Response response =
        http.get(
            filtered().toUriString(),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_FORMS_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.DOMINIQUE.basic());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_FORMS_JSON)).isTrue();
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("private, no-cache");
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$._templates"))
        .containsOnlyKeys("default");
    assertThat(JsonPath.<String>read(response.body(), "$._templates.default.method"))
        .isEqualTo("POST");
    assertThat(JsonPath.<String>read(response.body(), "$._templates.default.contentType"))
        .isEqualTo("application/json");
    assertThat(JsonPath.<String>read(response.body(), "$._templates.default.target"))
        .isEqualTo(http.url(listings()));
    assertThat(
            JsonPath.<List<String>>read(response.body(), "$._templates.default.properties[*].name"))
        .containsExactly("title", "description", "condition", "zone", "delivery", "keywords");
    assertThat(inlineOptions(response, "condition"))
        .containsExactly(
            List.of(
                option("new", "Neuf"),
                option("very-good", "Très bon état"),
                option("good", "Bon état"),
                option("fair", "État correct"),
                option("for-parts", "Pour pièces")));
    assertThat(inlineOptions(response, "zone"))
        .containsExactly(
            List.of(
                option("03", "Allier (03)"),
                option("15", "Cantal (15)"),
                option("43", "Haute-Loire (43)"),
                option("63", "Puy-de-Dôme (63)")));
    assertThat(inlineOptions(response, "delivery"))
        .containsExactly(
            List.of(
                option("hand", "Remise en main propre uniquement"),
                option("shipping", "Envoi possible")));
  }

  /** HAL-FORMS exists only for a user who can publish, so an anonymous request has none. */
  @Test
  @Req("H-05")
  void returns406ToAnAnonymousRequestWhenOnlyHalFormsIsAcceptable() {
    Http.Response response =
        http.get(listings(), HttpHeaders.ACCEPT, MediaTypes.HAL_FORMS_JSON_VALUE);

    assertThat(response.code()).isEqualTo(406);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(JsonPath.<Integer>read(response.body(), "$.status")).isEqualTo(406);
    List<String> links = response.headerValues(HttpHeaders.LINK);
    assertThat(links).hasSize(4);
    for (String type :
        List.of("text/html", "application/atom+xml", "application/hal+json", "application/json")) {
      assertThat(links)
          .anySatisfy(link ->
              assertThat(link)
                  .contains(
                      "<" + http.url(listings()) + ">",
                      "rel=\"alternate\"",
                      "type=\"" + type + "\""));
    }
  }

  private static Map<String, String> option(String value, String prompt) {
    return Map.of("value", value, "prompt", prompt);
  }

  private static List<Object> inlineOptions(Http.Response response, String property) {
    return JsonPath.read(
        response.body(),
        "$._templates.default.properties[?(@.name == '" + property + "')].options.inline");
  }

  private UriComponentsBuilder filtered() {
    return TestListings.searchOfTheOldListings(http.url(listings()));
  }

  private static boolean isHal(String accept) {
    return accept.equals(MediaTypes.HAL_JSON_VALUE);
  }

  /** The markup of each result of a page, in order. */
  private static List<String> results(Http.Response page) {
    return RESULT.matcher(page.body()).results().map(MatchResult::group).toList();
  }

  private String result(Http.Response page, String listingId) {
    String link = "href=\"" + http.url(contract.path("listing", listingId)) + "\"";
    List<String> found = results(page).stream().filter(result -> result.contains(link)).toList();
    assertThat(found).as("results with the link of the listing").hasSize(1);
    return found.get(0);
  }

  /** The URL of each listing of a page, in order. */
  private static List<String> items(Http.Response response, String accept) {
    if (isHal(accept)) {
      return JsonPath.read(response.body(), "$._embedded.item[*]._links.self.href");
    }
    return ITEM_LINK
        .matcher(response.body())
        .results()
        .map(match -> HtmlUtils.htmlUnescape(match.group(1)))
        .toList();
  }

  /** The target of a link of the page, or null when the page has none. */
  private static String link(Http.Response response, String accept, String rel) {
    if (isHal(accept)) {
      Map<String, Map<String, String>> links = JsonPath.read(response.body(), "$._links");
      return links.containsKey(rel) ? links.get(rel).get("href") : null;
    }
    Matcher matcher =
        Pattern.compile("<a rel=\"" + rel + "\" href=\"([^\"]*)\">").matcher(response.body());
    return matcher.find() ? HtmlUtils.htmlUnescape(matcher.group(1)) : null;
  }

  private String listings() {
    return contract.path("listings");
  }
}
