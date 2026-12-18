package fr.uca.dons.messaging.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Alternates;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Pages;
import fr.uca.dons.support.TestConversations;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestLots;
import fr.uca.dons.support.TestUsers;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class UserConversationsPageTest extends FunctionalTest {

  @Test
  void showsTheConversationWithTheLatestMessageFirst() {
    String path = contract.path("user-conversations", TestUsers.CAMILLE_ID);

    Http.Response page = pageOf(path, TestUsers.CAMILLE);

    assertThatItIsAPage(page);
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(page.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(page.header(HttpHeaders.ETAG)).startsWith("W/\"0-");
    Alternates.assertTheAlternates(
        http.url(path),
        page.headerValues(HttpHeaders.LINK),
        List.of("application/prs.hal-forms+json"));
    assertThat(page.body())
        .containsOnlyOnce("<link rel=\"alternate\"")
        .contains(
            "<link rel=\"alternate\" type=\"application/prs.hal-forms+json\" href=\""
                + http.url(path)
                + "\">")
        .containsSubsequence(
            "<a rel=\"about\" href=\""
                + http.url(contract.path("listing", TestListings.MARKUP_ID))
                + "\">Table &lt;script&gt;alert(1)&lt;/script&gt; &amp; chaises</a>",
            "<time datetime=\"2026-06-12T09:00:00Z\">12 juin 2026</time>",
            "<a rel=\"item\" href=\""
                + http.url(contract.path("conversation", TestConversations.ABOUT_A_LISTING_ID))
                + "\">Voir la conversation</a>",
            "<a rel=\"about\" href=\""
                + http.url(contract.path("lot", TestLots.DOMINIQUE_REQUEST_ID))
                + "\">Un lot</a>",
            "<a rel=\"item\" href=\""
                + http.url(contract.path("conversation", TestConversations.ABOUT_A_REQUEST_ID))
                + "\">Voir la conversation</a>")
        .doesNotContain("<script", "Aucune conversation");
  }

  @Test
  void saysThatThereIsNoConversationYet() {
    TestUsers.Registered user = TestUsers.register(http, contract, "silent");

    Http.Response page = pageOf(contract.path("user-conversations", user.id()), user.account());

    assertThatItIsAPage(page);
    assertThat(Pages.main(page.body()))
        .contains("<p>Aucune conversation pour le moment.</p>")
        .doesNotContain("<li>");
  }

  private static void assertThatItIsAPage(Http.Response page) {
    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.body()).containsOnlyOnce("<h1>").contains("<h1>Mes conversations</h1>");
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
