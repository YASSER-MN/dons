package fr.uca.dons.messaging.application;

import fr.uca.dons.messaging.domain.Message;
import java.util.Optional;
import java.util.UUID;

public interface MessageRepository {

  /**
   * Also moves the date of the last message of the conversation, never back: two messages can be
   * stored in another order than that of their dates.
   */
  void add(Message message);

  /**
   * Keeps every other caller of this method for the same conversation waiting until the transaction
   * ends.
   */
  void lockConversation(UUID conversationId);

  /** Empty also when the message belongs to another conversation. */
  Optional<ListedMessage> find(UUID conversationId, UUID messageId);

  /** True also when the message belongs to another conversation. */
  boolean exists(UUID messageId);

  /** No cursor asks for the first page. */
  MessagePage list(UUID conversationId, MessageCursor cursor, int size);
}
