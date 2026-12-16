package fr.uca.dons.messaging.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.messaging.application.ConversationRepository;
import fr.uca.dons.messaging.application.ListedMessage;
import fr.uca.dons.messaging.application.MessageCursor;
import fr.uca.dons.messaging.application.MessagePage;
import fr.uca.dons.messaging.application.MessageRepository;
import fr.uca.dons.messaging.domain.Message;
import fr.uca.dons.shared.PageDirection;
import fr.uca.dons.support.TestConversations;
import fr.uca.dons.support.TestUsers;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@DataJdbcTest
// The database of the test profile, in PostgreSQL mode, not the default embedded one.
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import({JdbcConversationRepository.class, JdbcMessageRepository.class})
class MessageRepositoryTest {

  private static final UUID CONVERSATION = UUID.fromString(TestConversations.ABOUT_A_REQUEST_ID);

  private final MessageRepository messages;
  private final ConversationRepository conversations;

  MessageRepositoryTest(
      @Autowired MessageRepository messages, @Autowired ConversationRepository conversations) {
    this.messages = messages;
    this.conversations = conversations;
  }

  @Test
  void movesTheDateOfTheLastMessage() {
    Instant later = Instant.parse("2026-06-12T09:30:00Z");
    Message answer = message(later);

    messages.add(answer);

    assertThat(messages.find(CONVERSATION, answer.id()))
        .map(ListedMessage::message)
        .contains(answer);
    assertThat(lastMessageAt()).isEqualTo(later);
  }

  /** The only message of the fixture has the date 2026-06-11T18:00:00Z. */
  @Test
  void keepsTheDateWhenAnOlderMessageIsStoredLate() {
    messages.add(message(Instant.parse("2026-06-11T17:59:59Z")));

    assertThat(lastMessageAt()).isEqualTo(Instant.parse("2026-06-11T18:00:00Z"));
  }

  /** Two answers of the fixture share the instant 2026-06-12T09:00:00Z. */
  @Test
  void pagesThroughMessagesOfTheSameInstantByTheirId() {
    UUID conversation = UUID.fromString(TestConversations.ABOUT_A_LISTING_ID);
    UUID lower = UUID.fromString(TestConversations.MARKUP_MESSAGE_ID);
    UUID higher = UUID.fromString(TestConversations.LAST_MESSAGE_ID);
    Instant tie = Instant.parse("2026-06-12T09:00:00Z");

    MessagePage first = messages.list(conversation, null, 1);
    MessagePage second =
        messages.list(conversation, new MessageCursor(tie, higher, PageDirection.AFTER), 1);
    MessagePage back =
        messages.list(conversation, new MessageCursor(tie, lower, PageDirection.BEFORE), 1);

    assertThat(ids(first)).containsExactly(higher);
    assertThat(first.hasNext()).isTrue();
    assertThat(first.hasPrevious()).isFalse();
    assertThat(ids(second)).containsExactly(lower);
    assertThat(second.hasNext()).isTrue();
    assertThat(second.hasPrevious()).isTrue();
    assertThat(ids(back)).containsExactly(higher);
    assertThat(back.hasNext()).isTrue();
    assertThat(back.hasPrevious()).isFalse();
  }

  private static List<UUID> ids(MessagePage page) {
    return page.messages().stream().map(listed -> listed.message().id()).toList();
  }

  private Instant lastMessageAt() {
    return conversations.find(CONVERSATION).orElseThrow().conversation().lastMessageAt();
  }

  private static Message message(Instant createdAt) {
    return new Message(
        UUID.fromString("4f8a2c6e-0b1d-4e3f-8a7c-9d5b3f1e7a31"),
        CONVERSATION,
        UUID.fromString(TestUsers.DOMINIQUE_ID),
        "Venez demain.",
        createdAt);
  }
}
