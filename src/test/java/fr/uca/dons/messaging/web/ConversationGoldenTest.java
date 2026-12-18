package fr.uca.dons.messaging.web;

import fr.uca.dons.shared.web.GoldenPages;
import fr.uca.dons.support.Contract;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.TestConversations;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestUsers;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;

class ConversationGoldenTest extends FunctionalTest {

  /** The links of a golden page are paths with no context path: the page must not change. */
  private static final Contract PATHS = new Contract("");

  private final GoldenPages pages;

  ConversationGoldenTest(@Autowired ApplicationContext context) {
    this.pages = new GoldenPages(context);
  }

  @Test
  void rendersTheConversationPageAsItsGoldenFile() {
    pages.assertMatchesGoldenFile(
        "conversation", GoldenPages.Reader.SIGNED_IN, "messaging/conversation", aboutAListing());
  }

  private static ConversationPageView aboutAListing() {
    return new ConversationPageView(
        new ConversationView(
            PATHS.path("conversation", TestConversations.ABOUT_A_LISTING_ID),
            Instant.parse("2026-06-12T08:00:00Z"),
            Instant.parse("2026-06-13T09:00:00Z"),
            PATHS.path("user", TestUsers.DOMINIQUE_ID),
            PATHS.path("user", TestUsers.CAMILLE_ID),
            List.of(PATHS.path("listing", TestListings.MARKUP_ID)),
            PATHS.path("messages", TestConversations.ABOUT_A_LISTING_ID),
            PATHS.path("user-conversations", TestUsers.CAMILLE_ID)),
        "Dominique <b>Durand</b>",
        "Camille & Martin",
        "listing",
        List.of("Table <basse> & chaises"),
        PATHS.path("message-create-form", TestConversations.ABOUT_A_LISTING_ID));
  }
}
