package fr.uca.dons.listing.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.PublishedListings;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestUsers;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponentsBuilder;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

class ListingFeedTest extends FunctionalTest {

  private static final String ATOM = "http://www.w3.org/2005/Atom";

  private final PublishedListings published = new PublishedListings();

  @AfterEach
  void deleteThePublishedListings() {
    published.deleteAll(http, TestUsers.CAMILLE);
  }

  /** RFC 4287, sections 4.1.1 and 4.1.2: the elements that a feed and an entry must hold. */
  @Test
  @Req({"F-03", "F-05"})
  void returnsAnAtomFeedWithOneEntryForEachListingOfThePage() {
    Http.Response response =
        http.get(listings(), HttpHeaders.ACCEPT, MediaType.APPLICATION_ATOM_XML_VALUE);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CONTENT_TYPE))
        .isEqualTo("application/atom+xml;charset=UTF-8");
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(response.header(HttpHeaders.CACHE_CONTROL))
        .isEqualTo("public, max-age=30, s-maxage=60, stale-while-revalidate=30");
    assertThat(response.header(HttpHeaders.ETAG)).startsWith("W/\"");
    Element feed = parse(response).getDocumentElement();
    assertThat(feed.getNamespaceURI()).isEqualTo(ATOM);
    assertThat(feed.getLocalName()).isEqualTo("feed");
    assertThat(texts(feed, "id")).containsExactly(http.url(listings()));
    assertThat(texts(feed, "title")).containsExactly("Annonces");
    assertThat(children(feed, "author"))
        .singleElement()
        .satisfies(author -> assertThat(texts(author, "name")).containsExactly("Dons"));
    assertThat(links(feed, "self")).containsExactly(http.url(listings()));
    List<Element> entries = children(feed, "entry");
    assertThat(entries).hasSize(20);
    assertThat(entries)
        .allSatisfy(entry -> {
          assertThat(texts(entry, "id")).singleElement().asString().startsWith("urn:uuid:");
          assertThat(texts(entry, "title")).singleElement().asString().isNotBlank();
          assertThat(texts(entry, "updated")).singleElement().satisfies(Instant::parse);
          assertThat(texts(entry, "published")).singleElement().satisfies(Instant::parse);
          assertThat(links(entry, "alternate")).singleElement().asString().startsWith("http");
          assertThat(texts(entry, "summary")).singleElement().asString().isNotBlank();
        });
    Element table =
        entries.stream()
            .filter(entry ->
                texts(entry, "id").getFirst().equals("urn:uuid:" + TestListings.TIE_HIGHER_ID))
            .findFirst()
            .orElseThrow();
    assertThat(texts(table, "title")).containsExactly("Table de jardin");
    assertThat(texts(table, "updated")).containsExactly("2026-06-02T10:00:00Z");
    assertThat(texts(table, "published")).containsExactly("2026-06-01T09:00:00Z");
    assertThat(links(table, "alternate"))
        .containsExactly(http.url(contract.path("listing", TestListings.TIE_HIGHER_ID)));
    assertThat(texts(table, "summary")).containsExactly("Une table de jardin pliante en métal.");
  }

  /** RFC 4287, section 4.2.15: the feed changed when its newest entry changed. */
  @Test
  void datesTheFeedByItsNewestEntry() {
    Http.Response response =
        http.get(listings(), HttpHeaders.ACCEPT, MediaType.APPLICATION_ATOM_XML_VALUE);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CONTENT_TYPE))
        .isEqualTo("application/atom+xml;charset=UTF-8");
    Element feed = parse(response).getDocumentElement();
    String newest =
        children(feed, "entry").stream()
            .map(entry -> texts(entry, "updated").getFirst())
            .max(Comparator.comparing(Instant::parse))
            .orElseThrow();
    assertThat(texts(feed, "updated")).containsExactly(newest);
  }

  /**
   * RFC 5005, section 3: a paged feed links its pages with "next" and "previous". The page after
   * the newest old listing has a page before it, and that page links back.
   */
  @Test
  @Req({"H-15", "F-04"})
  void linksTheNextAndPreviousPagesWithTheFilters() {
    String page = filtered().queryParam("after", TestListings.OLD_NEWEST_ID).toUriString();

    Http.Response response =
        http.get(page, HttpHeaders.ACCEPT, MediaType.APPLICATION_ATOM_XML_VALUE);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CONTENT_TYPE))
        .isEqualTo("application/atom+xml;charset=UTF-8");
    Element feed = parse(response).getDocumentElement();
    assertThat(links(feed, "self")).containsExactly(page);
    String previous = filtered().queryParam("before", TestListings.OLD_SECOND_ID).toUriString();
    assertThat(links(feed, "previous")).containsExactly(previous);
    assertThat(links(feed, "next")).isEmpty();

    Http.Response before =
        http.get(previous, HttpHeaders.ACCEPT, MediaType.APPLICATION_ATOM_XML_VALUE);

    assertThat(before.code()).isEqualTo(200);
    assertThat(links(parse(before).getDocumentElement(), "next")).containsExactly(page);
  }

  /**
   * RFC 4287, section 4.2.7.2: the feed names the other representations of the same search, in its
   * links and in its Link header. Without credentials no HAL-FORMS representation exists.
   */
  @Test
  void namesThePageAndHalInTheAlternatesOfTheFeedForAnAnonymousClient() {
    String page = filtered().queryParam("after", TestListings.OLD_NEWEST_ID).toUriString();

    Http.Response response =
        http.get(page, HttpHeaders.ACCEPT, MediaType.APPLICATION_ATOM_XML_VALUE);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CONTENT_TYPE))
        .isEqualTo("application/atom+xml;charset=UTF-8");
    List<String> expected = List.of("text/html " + page, "application/hal+json " + page);
    assertThat(alternates(parse(response).getDocumentElement())).isEqualTo(expected);
    assertThat(response.headerValues(HttpHeaders.LINK))
        .containsExactly(
            "<" + page + ">;rel=\"alternate\";type=\"text/html\"",
            "<" + page + ">;rel=\"alternate\";type=\"application/hal+json\"");
  }

  /** An authenticated user gets the create template, so the HAL-FORMS representation exists. */
  @Test
  void namesHalFormsTooInTheAlternatesOfTheFeedForAnAuthenticatedUser() {
    String page = filtered().queryParam("after", TestListings.OLD_NEWEST_ID).toUriString();

    Http.Response response =
        http.get(
            page,
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_ATOM_XML_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CONTENT_TYPE))
        .isEqualTo("application/atom+xml;charset=UTF-8");
    assertThat(response.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("private, no-cache");
    List<String> expected =
        List.of(
            "text/html " + page,
            "application/hal+json " + page,
            "application/prs.hal-forms+json " + page);
    assertThat(alternates(parse(response).getDocumentElement())).isEqualTo(expected);
    assertThat(response.headerValues(HttpHeaders.LINK))
        .containsExactly(
            "<" + page + ">;rel=\"alternate\";type=\"text/html\"",
            "<" + page + ">;rel=\"alternate\";type=\"application/hal+json\"",
            "<" + page + ">;rel=\"alternate\";type=\"application/prs.hal-forms+json\"");
  }

  /**
   * RFC 4287, section 4.2.6: the id names the feed, not the page; a reader that follows "next"
   * stays in the same feed.
   */
  @Test
  void givesEveryPageOfOneSearchTheSameFeedId() {
    String first = filtered().toUriString();
    String later = filtered().queryParam("after", TestListings.OLD_NEWEST_ID).toUriString();

    Http.Response firstPage =
        http.get(first, HttpHeaders.ACCEPT, MediaType.APPLICATION_ATOM_XML_VALUE);
    Http.Response laterPage =
        http.get(later, HttpHeaders.ACCEPT, MediaType.APPLICATION_ATOM_XML_VALUE);

    assertThat(firstPage.code()).isEqualTo(200);
    assertThat(laterPage.code()).isEqualTo(200);
    assertThat(laterPage.header(HttpHeaders.CONTENT_TYPE))
        .isEqualTo("application/atom+xml;charset=UTF-8");
    Element laterFeed = parse(laterPage).getDocumentElement();
    assertThat(links(laterFeed, "self")).containsExactly(later);
    assertThat(texts(parse(firstPage).getDocumentElement(), "id")).containsExactly(first);
    assertThat(texts(laterFeed, "id")).containsExactly(first);
  }

  /** The text of a listing reaches the feed as text: no markup of the author becomes an element. */
  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "title|Table <script>alert(1)</script> & chaises|<title>Table &lt;script&gt;alert(1)&lt;/script&gt; &amp; chaises</title>",
        "summary|Une table et <b>quatre</b> chaises.|<summary>Une table et &lt;b&gt;quatre&lt;/b&gt; chaises.</summary>"
      })
  @Req("S-03")
  void escapesTheTextOfEachElement(String element, String text, String escaped) {
    String search =
        UriComponentsBuilder.fromUriString(http.url(listings()))
            .queryParam("q", "chaises")
            .toUriString();

    Http.Response response =
        http.get(search, HttpHeaders.ACCEPT, MediaType.APPLICATION_ATOM_XML_VALUE);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CONTENT_TYPE))
        .isEqualTo("application/atom+xml;charset=UTF-8");
    assertThat(response.body()).contains(escaped).doesNotContain("<script", "<b>");
    Element entry =
        children(parse(response).getDocumentElement(), "entry").stream()
            .filter(each -> texts(each, "id").equals(List.of("urn:uuid:" + TestListings.MARKUP_ID)))
            .findFirst()
            .orElseThrow();
    assertThat(children(entry, element))
        .singleElement()
        .satisfies(value -> {
          assertThat(value.getTextContent()).isEqualTo(text);
          assertThat(value.getElementsByTagNameNS("*", "*").getLength()).isZero();
        });
  }

  /**
   * XML 1.0, section 2.2: a control character other than tab, line feed and carriage return is not
   * a character of XML, even as a reference, and one of them would make the whole feed unreadable.
   */
  @Test
  void dropsTheCharactersThatXmlForbidsFromTheTextOfAnEntry() {
    Http.Response created =
        http.send(
            HttpMethod.POST,
            listings(),
            """
            {"title": "Gueridon \\u0001bas",
             "description": "Un gueridon\\u001f rond.",
             "condition": "good",
             "zone": "63",
             "delivery": "hand",
             "keywords": ["gueridon"]}
            """,
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());
    assertThat(created.code()).isEqualTo(201);
    published.add(created.header(HttpHeaders.LOCATION));
    String search =
        UriComponentsBuilder.fromUriString(http.url(listings()))
            .queryParam("q", "gueridon")
            .toUriString();

    Http.Response response =
        http.get(search, HttpHeaders.ACCEPT, MediaType.APPLICATION_ATOM_XML_VALUE);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CONTENT_TYPE))
        .isEqualTo("application/atom+xml;charset=UTF-8");
    Element entry = children(parse(response).getDocumentElement(), "entry").getFirst();
    assertThat(texts(entry, "title")).containsExactly("Gueridon bas");
    assertThat(texts(entry, "summary")).containsExactly("Un gueridon rond.");
  }

  @Test
  @Req("T-10")
  void returnsTheFeedInEnglishWhenAcceptLanguageIsEnglish() {
    Http.Response response =
        http.get(
            listings(),
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_ATOM_XML_VALUE,
            HttpHeaders.ACCEPT_LANGUAGE,
            "en");

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CONTENT_TYPE))
        .isEqualTo("application/atom+xml;charset=UTF-8");
    assertThat(response.headerValues(HttpHeaders.CONTENT_LANGUAGE)).containsExactly("en");
    Element feed = parse(response).getDocumentElement();
    assertThat(feed.getAttributeNS("http://www.w3.org/XML/1998/namespace", "lang")).isEqualTo("en");
    assertThat(texts(feed, "title")).containsExactly("Listings");
  }

  /**
   * Each representation links to the others. A browser and a feed reader find a feed by its head
   * link of the Atom type.
   */
  @Test
  void namesTheFeedInTheAlternatesOfThePage() {
    String page = filtered().toUriString();

    Http.Response response = http.get(page, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.headerValues(HttpHeaders.LINK))
        .hasSize(2)
        .anySatisfy(link ->
            assertThat(link)
                .contains("<" + page + ">", "rel=\"alternate\"", "type=\"application/hal+json\""))
        .anySatisfy(link ->
            assertThat(link)
                .contains("<" + page + ">", "rel=\"alternate\"", "type=\"application/atom+xml\""));
    String href = page.replace("&", "&amp;").replace("=", "&#x3D;");
    assertThat(response.body())
        .contains(
            "<link rel=\"alternate\" type=\"application/hal+json\" href=\"" + href + "\">",
            "<link rel=\"alternate\" type=\"application/atom+xml\" href=\"" + href + "\">");
    assertThat(response.body().split("<link rel=\"alternate\"", -1)).hasSize(3);
  }

  /** RFC 4287, section 4.1.1: a feed holds exactly one updated element, entries or not. */
  @Test
  void returnsAFeedWithNoEntryAndOneUpdatedDateWhenNoListingMatches() {
    String nothing =
        UriComponentsBuilder.fromUriString(http.url(listings()))
            .queryParam("q", "zzzz")
            .toUriString();

    Http.Response response =
        http.get(nothing, HttpHeaders.ACCEPT, MediaType.APPLICATION_ATOM_XML_VALUE);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CONTENT_TYPE))
        .isEqualTo("application/atom+xml;charset=UTF-8");
    assertThat(response.header(HttpHeaders.ETAG)).startsWith("W/\"");
    Element feed = parse(response).getDocumentElement();
    assertThat(children(feed, "entry")).isEmpty();
    assertThat(texts(feed, "updated")).singleElement().satisfies(Instant::parse);
    assertThat(texts(feed, "id")).containsExactly(nothing);
  }

  /**
   * An empty page has no listing to date it, and its date must not change its tag between two
   * reads.
   */
  @Test
  @Req("H-08")
  void returns304ToTheTagOfAnEmptyFeed() {
    String nothing =
        UriComponentsBuilder.fromUriString(http.url(listings()))
            .queryParam("q", "zzzz")
            .toUriString();
    Http.Response first =
        http.get(nothing, HttpHeaders.ACCEPT, MediaType.APPLICATION_ATOM_XML_VALUE);
    assertThat(first.code()).isEqualTo(200);

    Http.Response again =
        http.get(
            nothing,
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_ATOM_XML_VALUE,
            HttpHeaders.IF_NONE_MATCH,
            first.header(HttpHeaders.ETAG));

    assertThat(again.code()).isEqualTo(304);
    assertThat(again.header(HttpHeaders.ETAG)).isEqualTo(first.header(HttpHeaders.ETAG));
    assertThat(again.headerValues(HttpHeaders.CACHE_CONTROL))
        .isEqualTo(first.headerValues(HttpHeaders.CACHE_CONTROL));
    assertThat(again.headerValues(HttpHeaders.VARY))
        .isEqualTo(first.headerValues(HttpHeaders.VARY));
    assertThat(again.body()).isEmpty();
  }

  private static Document parse(Http.Response response) {
    try {
      DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
      factory.setNamespaceAware(true);
      factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
      return factory
          .newDocumentBuilder()
          .parse(new ByteArrayInputStream(response.body().getBytes(StandardCharsets.UTF_8)));
    } catch (Exception e) {
      throw new AssertionError("The body is not well-formed XML: " + response.body(), e);
    }
  }

  /** The child elements of the Atom namespace with this name, in order. */
  private static List<Element> children(Element parent, String name) {
    List<Element> found = new ArrayList<>();
    for (Node child = parent.getFirstChild(); child != null; child = child.getNextSibling()) {
      if (child instanceof Element element
          && ATOM.equals(element.getNamespaceURI())
          && name.equals(element.getLocalName())) {
        found.add(element);
      }
    }
    return found;
  }

  private static List<String> texts(Element parent, String name) {
    return children(parent, name).stream().map(Element::getTextContent).toList();
  }

  /** The targets of the links with this relation. */
  private static List<String> links(Element parent, String rel) {
    return children(parent, "link").stream()
        .filter(link -> rel.equals(link.getAttribute("rel")))
        .map(link -> link.getAttribute("href"))
        .toList();
  }

  /** The type and the target of each feed-level alternate link, in document order. */
  private static List<String> alternates(Element feed) {
    return children(feed, "link").stream()
        .filter(link -> "alternate".equals(link.getAttribute("rel")))
        .map(link -> link.getAttribute("type") + " " + link.getAttribute("href"))
        .toList();
  }

  private UriComponentsBuilder filtered() {
    return TestListings.searchOfTheOldListings(http.url(listings()));
  }

  private String listings() {
    return contract.path("listings");
  }
}
