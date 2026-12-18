package fr.uca.dons.messaging.web;

import fr.uca.dons.shared.web.GoldenPages;
import fr.uca.dons.shared.web.Pagination;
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
import org.springframework.web.util.UriComponentsBuilder;

class UserConversationsGoldenTest extends FunctionalTest {

  /** The links of a golden page are paths with no context path: the page must not change. */
  private static final Contract PATHS = new Contract("");

  private static final String SELF = PATHS.path("user-conversations", TestUsers.CAMILLE_ID);

  private final GoldenPages pages;

  UserConversationsGoldenTest(@Autowired ApplicationContext context) {
    this.pages = new GoldenPages(context);
  }

  @Test
  void rendersTheConversationsPageAsItsGoldenFile() {
    pages.assertMatchesGoldenFile(
        "conversations",
        GoldenPages.Reader.SIGNED_IN,
        "messaging/conversations",
        new ConversationsPageView(
            SELF,
            Pagination.of(List.of(selfWith("before", "b")), List.of(selfWith("after", "a"))),
            List.of(aboutAListing(), aboutADeletedLot())));
  }

  @Test
  void rendersTheEmptyPageAsItsGoldenFile() {
    pages.assertMatchesGoldenFile(
        "conversations-empty",
        GoldenPages.Reader.SIGNED_IN,
        "messaging/conversations",
        new ConversationsPageView(SELF, Pagination.of(List.of(), List.of()), List.of()));
  }

  private static String selfWith(String parameter, String cursor) {
    return UriComponentsBuilder.fromPath(SELF).queryParam(parameter, cursor).toUriString();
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
            SELF),
        "Dominique <b>Durand</b>",
        "Camille & Martin",
        "listing",
        List.of("Table <basse> & chaises"),
        PATHS.path("message-create-form", TestConversations.ABOUT_A_LISTING_ID));
  }

  private static ConversationPageView aboutADeletedLot() {
    return new ConversationPageView(
        new ConversationView(
            PATHS.path("conversation", TestConversations.ABOUT_A_REQUEST_ID),
            Instant.parse("2026-06-11T18:00:00Z"),
            Instant.parse("2026-06-11T18:00:00Z"),
            PATHS.path("user", TestUsers.CAMILLE_ID),
            PATHS.path("user", TestUsers.DOMINIQUE_ID),
            List.of(),
            PATHS.path("messages", TestConversations.ABOUT_A_REQUEST_ID),
            SELF),
        "Camille & Martin",
        "Dominique <b>Durand</b>",
        "lot",
        List.of(),
        PATHS.path("message-create-form", TestConversations.ABOUT_A_REQUEST_ID));
  }
}
