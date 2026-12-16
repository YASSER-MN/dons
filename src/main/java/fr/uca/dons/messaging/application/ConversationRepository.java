package fr.uca.dons.messaging.application;

import fr.uca.dons.messaging.domain.Conversation;
import fr.uca.dons.messaging.domain.Message;
import fr.uca.dons.messaging.domain.Subject;
import java.util.Optional;
import java.util.UUID;

public interface ConversationRepository {

  Optional<ListedConversation> find(UUID conversationId);

  /** The conversations of the user as donor or taker. No cursor asks for the first page. */
  ConversationPage list(UUID userId, ConversationCursor cursor, int size);

  Optional<UUID> findIdOf(Subject subject, UUID takerId);

  /**
   * Stores the conversation and its first message. Refuses with a {@code DuplicateKeyException}
   * when the taker already has a conversation about the subject.
   */
  void add(Conversation conversation, Message firstMessage);
}
