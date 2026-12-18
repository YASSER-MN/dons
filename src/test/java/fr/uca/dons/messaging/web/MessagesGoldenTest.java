package fr.uca.dons.messaging.web;

import fr.uca.dons.shared.web.GoldenPages;
import fr.uca.dons.shared.web.Pagination;
import fr.uca.dons.support.Contract;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.TestConversations;
import fr.uca.dons.support.TestUsers;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.web.util.UriComponentsBuilder;

class MessagesGoldenTest extends FunctionalTest {

  /** The links of a golden page are paths with no context path: the page must not change. */
  private static final Contract PATHS = new Contract("");

  private static final String SELF = PATHS.path("messages", TestConversations.ABOUT_A_LISTING_ID);

  private final GoldenPages pages;

  MessagesGoldenTest(@Autowired ApplicationContext context) {
    this.pages = new GoldenPages(context);
  }

  @Test
  void rendersTheMessagesPageAsItsGoldenFile() {
    pages.assertMatchesGoldenFile(
        "messages",
        GoldenPages.Reader.SIGNED_IN,
        "messaging/messages",
        new MessagesPageView(
            SELF,
            PATHS.path("conversation", TestConversations.ABOUT_A_LISTING_ID),
            PATHS.path("message-create-form", TestConversations.ABOUT_A_LISTING_ID),
            Pagination.of(List.of(selfWith("before", "b")), List.of(selfWith("after", "a"))),
            List.of(theAnswer(), theFirstMessage())));
  }

  private static String selfWith(String parameter, String cursor) {
    return UriComponentsBuilder.fromPath(SELF).queryParam(parameter, cursor).toUriString();
  }

  private static MessagePageView theAnswer() {
    return new MessagePageView(
        new MessageView(
            PATHS.path(
                "message",
                TestConversations.ABOUT_A_LISTING_ID,
                TestConversations.MARKUP_MESSAGE_ID),
            "Oui, <b>toujours</b>.\nPassez samedi & dimanche.",
            Instant.parse("2026-06-12T09:00:00Z"),
            PATHS.path("user", TestUsers.DOMINIQUE_ID),
            SELF),
        "Dominique <b>Durand</b>",
        List.of("Oui, <b>toujours</b>.", "Passez samedi & dimanche."));
  }

  private static MessagePageView theFirstMessage() {
    return new MessagePageView(
        new MessageView(
            PATHS.path(
                "message",
                TestConversations.ABOUT_A_LISTING_ID,
                TestConversations.FIRST_MESSAGE_ID),
            "Bonjour",
            Instant.parse("2026-06-12T08:00:00Z"),
            PATHS.path("user", TestUsers.CAMILLE_ID),
            SELF),
        "Camille & Martin",
        List.of("Bonjour"));
  }
}
