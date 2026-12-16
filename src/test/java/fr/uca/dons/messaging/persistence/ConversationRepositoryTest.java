package fr.uca.dons.messaging.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.messaging.application.ConversationCursor;
import fr.uca.dons.messaging.application.ConversationPage;
import fr.uca.dons.messaging.application.ConversationRepository;
import fr.uca.dons.messaging.application.ListedConversation;
import fr.uca.dons.messaging.domain.Conversation;
import fr.uca.dons.messaging.domain.Message;
import fr.uca.dons.messaging.domain.Subject;
import fr.uca.dons.shared.PageDirection;
import fr.uca.dons.support.TestConversations;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestLots;
import fr.uca.dons.support.TestUsers;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;

@DataJdbcTest
// The database of the test profile, in PostgreSQL mode, not the default embedded one.
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import({JdbcConversationRepository.class, JdbcMessageRepository.class})
class ConversationRepositoryTest {

  private static final UUID CAMILLE = UUID.fromString(TestUsers.CAMILLE_ID);
  private static final UUID DOMINIQUE = UUID.fromString(TestUsers.DOMINIQUE_ID);

  private final ConversationRepository conversations;
  private final JdbcClient jdbc;

  ConversationRepositoryTest(
      @Autowired ConversationRepository conversations, @Autowired JdbcClient jdbc) {
    this.conversations = conversations;
    this.jdbc = jdbc;
  }

  @Test
  void storesTheConversationWithItsFirstMessage() {
    Instant now = Instant.parse("2026-06-13T08:00:00Z");
    Conversation started =
        new Conversation(
            UUID.fromString("2b7d9f1a-6c3e-4a5b-9d8f-1e0c4b6a5d11"),
            new Subject.OfListing(UUID.fromString(TestListings.PERCENT_ID)),
            DOMINIQUE,
            CAMILLE,
            now,
            now,
            0);
    UUID messageId = UUID.fromString("4f8a2c6e-0b1d-4e3f-8a7c-9d5b3f1e7a11");

    conversations.add(started, new Message(messageId, started.id(), CAMILLE, "Bonjour", now));

    assertThat(conversations.find(started.id()))
        .map(ListedConversation::conversation)
        .contains(started);
    // No method of the repository reads a message.
    assertThat(
            jdbc.sql("select text from messages where conversation_id = :id")
                .param("id", started.id())
                .query(String.class)
                .list())
        .containsExactly("Bonjour");
  }

  @Test
  void keepsTheConversationWhenItsLotIsDeleted() {
    UUID id = UUID.fromString(TestConversations.ABOUT_A_REQUEST_ID);

    jdbc.sql("delete from lots where id = :id")
        .param("id", UUID.fromString(TestLots.DOMINIQUE_REQUEST_ID))
        .update();

    Instant written = Instant.parse("2026-06-11T18:00:00Z");
    assertThat(conversations.find(id))
        .map(ListedConversation::conversation)
        .contains(new Conversation(id, null, CAMILLE, DOMINIQUE, written, written, 0));
  }

  /** The instant lies after those of the other tests, so the three come first in the list. */
  @Test
  void pagesThroughConversationsOfTheSameInstantByTheirId() {
    Instant tie = Instant.parse("2099-01-01T08:00:00Z");
    UUID lowest = addAboutAListing(TestListings.PERCENT_ID, "21", tie);
    UUID middle = addAboutAListing(TestListings.TIE_LOWER_ID, "22", tie);
    UUID highest = addAboutAListing(TestListings.TIE_HIGHER_ID, "23", tie);

    ConversationPage first = conversations.list(CAMILLE, null, 2);
    ConversationPage second =
        conversations.list(CAMILLE, new ConversationCursor(tie, middle, PageDirection.AFTER), 1);
    ConversationPage back =
        conversations.list(CAMILLE, new ConversationCursor(tie, lowest, PageDirection.BEFORE), 1);

    assertThat(ids(first)).containsExactly(highest, middle);
    assertThat(first.hasNext()).isTrue();
    assertThat(first.hasPrevious()).isFalse();
    assertThat(ids(second)).containsExactly(lowest);
    assertThat(second.hasPrevious()).isTrue();
    assertThat(ids(back)).containsExactly(middle);
    assertThat(back.hasNext()).isTrue();
    assertThat(back.hasPrevious()).isTrue();
  }

  private UUID addAboutAListing(String listingId, String idEnd, Instant instant) {
    UUID id = UUID.fromString("2b7d9f1a-6c3e-4a5b-9d8f-1e0c4b6a5d" + idEnd);
    UUID messageId = UUID.fromString("4f8a2c6e-0b1d-4e3f-8a7c-9d5b3f1e7a" + idEnd);
    conversations.add(
        new Conversation(
            id,
            new Subject.OfListing(UUID.fromString(listingId)),
            DOMINIQUE,
            CAMILLE,
            instant,
            instant,
            0),
        new Message(messageId, id, CAMILLE, "Bonjour", instant));
    return id;
  }

  private static List<UUID> ids(ConversationPage page) {
    return page.conversations().stream().map(listed -> listed.conversation().id()).toList();
  }
}
