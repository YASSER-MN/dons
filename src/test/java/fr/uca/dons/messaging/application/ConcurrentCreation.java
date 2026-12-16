package fr.uca.dons.messaging.application;

import fr.uca.dons.messaging.domain.Conversation;
import fr.uca.dons.messaging.domain.Message;
import fr.uca.dons.messaging.domain.Subject;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Commits a conversation of the same taker about the same subject just before each insert of a
 * request, as a second request would.
 */
public class ConcurrentCreation implements BeanPostProcessor {

  private final ObjectProvider<PlatformTransactionManager> transactions;
  private UUID committedId;

  // A provider: a manager taken here would be created before the other post-processors exist.
  ConcurrentCreation(ObjectProvider<PlatformTransactionManager> transactions) {
    this.transactions = transactions;
  }

  public UUID committedId() {
    return committedId;
  }

  @Override
  public Object postProcessAfterInitialization(Object bean, String beanName) {
    if (bean instanceof ConversationRepository stored) {
      return new CreationBeforeAdd(stored);
    }
    return bean;
  }

  private void commitBefore(
      ConversationRepository stored, Conversation conversation, Message firstMessage) {
    UUID id = UUID.randomUUID();
    Conversation earlier =
        new Conversation(
            id,
            conversation.subject(),
            conversation.donorId(),
            conversation.takerId(),
            conversation.createdAt(),
            conversation.lastMessageAt(),
            conversation.version());
    Message earlierMessage =
        new Message(
            UUID.randomUUID(),
            id,
            firstMessage.authorId(),
            firstMessage.text(),
            firstMessage.createdAt());
    TransactionTemplate other = new TransactionTemplate(transactions.getObject());
    other.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    other.executeWithoutResult(status -> stored.add(earlier, earlierMessage));
    committedId = id;
  }

  private class CreationBeforeAdd implements ConversationRepository {

    private final ConversationRepository stored;

    CreationBeforeAdd(ConversationRepository stored) {
      this.stored = stored;
    }

    @Override
    public Optional<ListedConversation> find(UUID conversationId) {
      return stored.find(conversationId);
    }

    @Override
    public ConversationPage list(UUID userId, ConversationCursor cursor, int size) {
      return stored.list(userId, cursor, size);
    }

    @Override
    public Optional<UUID> findIdOf(Subject subject, UUID takerId) {
      return stored.findIdOf(subject, takerId);
    }

    @Override
    public void add(Conversation conversation, Message firstMessage) {
      commitBefore(stored, conversation, firstMessage);
      stored.add(conversation, firstMessage);
    }
  }
}
