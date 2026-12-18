package fr.uca.dons.messaging.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Alternates;
import fr.uca.dons.support.CreatedLots;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Pages;
import fr.uca.dons.support.PublishedListings;
import fr.uca.dons.support.TestConversations;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestLots;
import fr.uca.dons.support.TestUsers;
import fr.uca.dons.support.Urls;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class ConversationPageTest extends FunctionalTest {

  private final PublishedListings published = new PublishedListings();
  private final CreatedLots lots = new CreatedLots();

  @Test
  void showsTheSubjectAndTheTwoParticipants() {
    String path = contract.path("conversation", TestConversations.ABOUT_A_LISTING_ID);

    Http.Response page = pageOf(path, TestUsers.CAMILLE);

    assertThatItIsAPage(page);
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(page.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    Alternates.assertTheAlternates(
        http.url(path), page.headerValues(HttpHeaders.LINK), List.of("application/hal+json"));
    assertThat(page.body())
        .containsOnlyOnce("<link rel=\"alternate\"")
        .contains(
            "<link rel=\"alternate\" type=\"application/hal+json\" href=\""
                + http.url(path)
                + "\">")
        .containsSubsequence(
            "<a rel=\"collection\" href=\""
                + http.url(contract.path("user-conversations", TestUsers.CAMILLE_ID))
                + "\">Mes conversations</a>",
            "<a rel=\"about\" href=\""
                + http.url(contract.path("listing", TestListings.MARKUP_ID))
                + "\">Table &lt;script&gt;alert(1)&lt;/script&gt; &amp; chaises</a>",
            "<a href=\""
                + http.url(contract.path("user", TestUsers.DOMINIQUE_ID))
                + "\">Dominique Durand</a>",
            "<a href=\""
                + http.url(contract.path("user", TestUsers.CAMILLE_ID))
                + "\">Camille Martin</a>")
        .doesNotContain("<script>");
  }

  @Test
  void linksToTheLotOfTheConversation() {
    Http.Response page =
        pageOf(
            contract.path("conversation", TestConversations.ABOUT_A_REQUEST_ID),
            TestUsers.DOMINIQUE);

    assertThatItIsAPage(page);
    assertThat(page.body())
        .containsOnlyOnce(
            "<a rel=\"about\" href=\""
                + http.url(contract.path("lot", TestLots.DOMINIQUE_REQUEST_ID))
                + "\">Un lot</a>");
  }

  @Test
  void linksToTheReplyForm() {
    Http.Response page =
        pageOf(
            contract.path("conversation", TestConversations.ABOUT_A_LISTING_ID), TestUsers.CAMILLE);

    assertThatItIsAPage(page);
    assertThat(page.body())
        .containsOnlyOnce(
            "<a href=\""
                + http.url(
                    contract.path("message-create-form", TestConversations.ABOUT_A_LISTING_ID))
                + "\">Écrire un message</a>");
  }

  @Test
  void holdsTheReplyThenTheMessages() {
    Http.Response page =
        pageOf(
            contract.path("conversation", TestConversations.ABOUT_A_LISTING_ID), TestUsers.CAMILLE);

    assertThatItIsAPage(page);
    assertThat(Pages.actions(page.body()))
        .containsExactly(
            "<p><a href=\""
                + http.url(
                    contract.path("message-create-form", TestConversations.ABOUT_A_LISTING_ID))
                + "\">Écrire un message</a></p>",
            "<p><a href=\""
                + http.url(contract.path("messages", TestConversations.ABOUT_A_LISTING_ID))
                + "\">Messages de la conversation</a></p>");
  }

  /** The page of the listing answers 410, so its title is no longer shown here either. */
  @Test
  void hidesTheTitleOfADeletedListing() {
    TestUsers.Account donor = TestUsers.register(http, contract, "pagegoner").account();
    TestUsers.Account reader = TestUsers.register(http, contract, "pageasker").account();
    String listing = published.publish(http, contract, donor, TestLots.listingTitled("Lampadaire"));
    String conversation =
        TestConversations.start(
            http,
            contract,
            reader,
            TestConversations.bodyAboutListing(Urls.lastSegment(listing), "Encore là ?"));
    String path = contract.path("conversation", Urls.lastSegment(conversation));
    assertThat(pageOf(path, reader).body()).contains("Lampadaire");

    published.delete(http, donor, listing);

    Http.Response page = pageOf(path, reader);
    assertThatItIsAPage(page);
    assertThat(page.body())
        .contains("<dd>Une annonce supprimée</dd>")
        .doesNotContain("Lampadaire", "rel=\"about\"");
  }

  @Test
  void namesTheDeletedLotWithNoLink() {
    TestUsers.Registered donor = TestUsers.register(http, contract, "pagelotgoner");
    TestUsers.Account reader = TestUsers.register(http, contract, "pagelotasker").account();
    String listing =
        published.publish(http, contract, donor.account(), TestLots.listingTitled("Tabourets"));
    String offer = lots.create(http, contract, donor, listing);
    String conversation =
        TestConversations.start(
            http,
            contract,
            reader,
            TestConversations.bodyAboutLot(Urls.lastSegment(offer), "Encore là ?"));

    lots.deleteAll(http);
    published.delete(http, donor.account(), listing);

    Http.Response page =
        pageOf(contract.path("conversation", Urls.lastSegment(conversation)), reader);
    assertThatItIsAPage(page);
    assertThat(page.body()).contains("<dd>Un lot supprimé</dd>").doesNotContain("rel=\"about\"");
  }

  private static void assertThatItIsAPage(Http.Response page) {
    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.body()).containsOnlyOnce("<h1>").contains("<h1>Conversation</h1>");
  }

  private Http.Response pageOf(String path, TestUsers.Account reader) {
    return http.get(
        path,
        HttpHeaders.ACCEPT,
        BROWSER_ACCEPT,
        HttpHeaders.COOKIE,
        TestUsers.authCookie(TestUsers.login(http, contract, reader)));
  }
}
