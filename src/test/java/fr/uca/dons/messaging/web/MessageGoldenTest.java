package fr.uca.dons.messaging.web;

import fr.uca.dons.shared.web.GoldenPages;
import fr.uca.dons.support.Contract;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.TestConversations;
import fr.uca.dons.support.TestUsers;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;

class MessageGoldenTest extends FunctionalTest {

  /** The links of a golden page are paths with no context path: the page must not change. */
  private static final Contract PATHS = new Contract("");

  private final GoldenPages pages;

  MessageGoldenTest(@Autowired ApplicationContext context) {
    this.pages = new GoldenPages(context);
  }

  @Test
  void rendersTheMessageWithItsLinesAsItsGoldenFile() {
    pages.assertMatchesGoldenFile(
        "message",
        GoldenPages.Reader.SIGNED_IN,
        "messaging/message",
        new MessagePageView(
            new MessageView(
                PATHS.path(
                    "message",
                    TestConversations.ABOUT_A_LISTING_ID,
                    TestConversations.MARKUP_MESSAGE_ID),
                "Oui, <b>toujours</b>.\n\nPassez samedi & dimanche.",
                Instant.parse("2026-06-12T09:00:00Z"),
                PATHS.path("user", TestUsers.DOMINIQUE_ID),
                PATHS.path("messages", TestConversations.ABOUT_A_LISTING_ID)),
            "Dominique <b>Durand</b>",
            List.of("Oui, <b>toujours</b>.", "", "Passez samedi & dimanche.")));
  }
}
