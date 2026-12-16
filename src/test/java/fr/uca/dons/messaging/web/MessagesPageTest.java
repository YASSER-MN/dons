package fr.uca.dons.messaging.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.TestConversations;
import fr.uca.dons.support.TestUsers;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class MessagesPageTest extends FunctionalTest {

  @Test
  void linksToTheReplyForm() {
    Http.Response page =
        http.get(
            contract.path("messages", TestConversations.ABOUT_A_LISTING_ID),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.COOKIE,
            TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE)));

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(page.body())
        .contains("<h1>Messages de la conversation</h1>")
        .containsOnlyOnce(
            "<a href=\""
                + http.url(
                    contract.path("message-create-form", TestConversations.ABOUT_A_LISTING_ID))
                + "\">Écrire un message</a>");
  }
}
