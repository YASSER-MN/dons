package fr.uca.dons.search.web;

import static fr.uca.dons.support.AtomDocument.children;
import static fr.uca.dons.support.AtomDocument.links;
import static fr.uca.dons.support.AtomDocument.texts;
import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.AtomDocument;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestNotifications;
import fr.uca.dons.support.TestUsers;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.w3c.dom.Element;

class NotificationsFeedTest extends FunctionalTest {

  private static final String ATOM_UTF_8 = "application/atom+xml;charset=UTF-8";

  /**
   * RFC 4287, sections 4.1.1 and 4.1.2. An entry with no content links its alternate: the page of
   * the listing.
   */
  @Test
  @Req({"F-07", "H-07", "H-10"})
  void returnsOneEntryForEachNotification() {
    Http.Response response = readFeedOfDominique();

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CONTENT_TYPE)).isEqualTo(ATOM_UTF_8);
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("private, no-cache");
    assertThat(response.header(HttpHeaders.ETAG)).startsWith("W/\"0-");
    Element feed = AtomDocument.feed(response);
    assertThat(AtomDocument.isAtom(feed)).isTrue();
    assertThat(texts(feed, "title")).containsExactly("Notifications");
    assertThat(children(feed, "author"))
        .singleElement()
        .satisfies(author -> assertThat(texts(author, "name")).containsExactly("Dons"));
    List<Element> entries = children(feed, "entry");
    assertThat(entries.stream().flatMap(entry -> texts(entry, "id").stream()))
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
    assertThat(entries.stream().flatMap(entry -> texts(entry, "title").stream()))
        .containsExactly("Vélo de ville", "Vélo de ville", "Jeu de société", "Vase en verre");
    assertThat(entries.stream().flatMap(entry -> texts(entry, "published").stream()))
        .containsExactly(
            "2026-03-02T09:15:00Z",
            "2026-03-02T09:15:00Z",
            "2026-01-10T09:00:00Z",
            "2026-01-10T09:00:00Z");
    assertThat(links(entries.getLast(), "alternate"))
        .containsExactly(
            "text/html " + http.url(contract.path("listing", TestListings.OLD_SECOND_ID)));
  }

  /** RFC 5005, section 3: the last page of a paged feed has no next link. */
  @Test
  void carriesNoNextLinkWhenNotificationsFitOnePage() {
    Http.Response response = readFeedOfDominique();

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CONTENT_TYPE)).isEqualTo(ATOM_UTF_8);
    assertThat(links(AtomDocument.feed(response), "next")).isEmpty();
  }

  /**
   * An entry shows the current title of its listing, so it changes with the listing (RFC 4287,
   * section 4.2.15): the bicycle was updated after its notification, the two older listings before
   * theirs.
   */
  @Test
  void datesEachEntryByItsLaterChange() {
    Http.Response response = readFeedOfDominique();

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CONTENT_TYPE)).isEqualTo(ATOM_UTF_8);
    assertThat(
            children(AtomDocument.feed(response), "entry").stream()
                .flatMap(entry -> texts(entry, "updated").stream()))
        .containsExactly(
            "2026-03-04T18:40:00Z",
            "2026-03-04T18:40:00Z",
            "2026-01-10T09:00:00Z",
            "2026-01-10T09:00:00Z");
  }

  /** RFC 4287, section 4.2.15: the feed changes when its newest entry changes. */
  @Test
  void datesTheFeedByItsNewestEntry() {
    Http.Response response = readFeedOfDominique();

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CONTENT_TYPE)).isEqualTo(ATOM_UTF_8);
    assertThat(texts(AtomDocument.feed(response), "updated"))
        .containsExactly("2026-03-04T18:40:00Z");
  }

  /** RFC 5005, section 3: every page of the collection belongs to one feed, named by its URL. */
  @Test
  @Req({"F-07", "H-07"})
  void namesThePageAndHalInTheAlternatesOfTheFeed() {
    String path = contract.path("notifications", TestUsers.DOMINIQUE_ID);

    Http.Response response = readFeedOfDominique();

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CONTENT_TYPE)).isEqualTo(ATOM_UTF_8);
    assertThat(response.headerValues(HttpHeaders.LINK))
        .containsExactly(
            "<" + http.url(path) + ">;rel=\"alternate\";type=\"text/html\"",
            "<" + http.url(path) + ">;rel=\"alternate\";type=\"application/hal+json\"");
    Element feed = AtomDocument.feed(response);
    assertThat(texts(feed, "id")).containsExactly(http.url(path));
    assertThat(links(feed, "self")).containsExactly("application/atom+xml " + http.url(path));
    assertThat(links(feed, "alternate"))
        .containsExactly("text/html " + http.url(path), "application/hal+json " + http.url(path));
    assertThat(response.body()).doesNotContain(MediaTypes.HAL_FORMS_JSON_VALUE);
  }

  private Http.Response readFeedOfDominique() {
    return http.get(
        contract.path("notifications", TestUsers.DOMINIQUE_ID),
        HttpHeaders.ACCEPT,
        MediaType.APPLICATION_ATOM_XML_VALUE,
        HttpHeaders.AUTHORIZATION,
        TestUsers.DOMINIQUE.basic());
  }
}
