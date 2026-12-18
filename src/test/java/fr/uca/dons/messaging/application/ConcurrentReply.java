package fr.uca.dons.messaging.application;

import fr.uca.dons.messaging.domain.Message;
import fr.uca.dons.support.Http;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import org.springframework.beans.factory.config.BeanPostProcessor;

/** Sends a second request while a first one is about to insert its message. */
public class ConcurrentReply implements BeanPostProcessor {

  private final AtomicReference<Runnable> armed = new AtomicReference<>();
  private volatile CompletableFuture<Void> atTheLock = new CompletableFuture<>();
  private volatile CompletableFuture<Http.Response> answer;

  /**
   * The first request goes on when the second has its answer, or waits for the lock that the first
   * one holds.
   */
  public void sendDuringTheNextInsert(Supplier<Http.Response> request) {
    armed.set(() -> {
      atTheLock = new CompletableFuture<>();
      answer = CompletableFuture.supplyAsync(request);
      CompletableFuture.anyOf(answer, atTheLock).join();
    });
  }

  /** The first request goes on when the second has its answer: they must not share a lock. */
  public void completeDuringTheNextInsert(Supplier<Http.Response> request) {
    armed.set(() -> answer = CompletableFuture.completedFuture(request.get()));
  }

  public Http.Response answer() {
    return answer.join();
  }

  @Override
  public Object postProcessAfterInitialization(Object bean, String beanName) {
    if (bean instanceof MessageRepository stored) {
      return new RequestBeforeAdd(stored);
    }
    return bean;
  }

  private void sendTheArmedRequest() {
    Runnable request = armed.getAndSet(null);
    if (request != null) {
      request.run();
    }
  }

  private class RequestBeforeAdd implements MessageRepository {

    private final MessageRepository stored;

    RequestBeforeAdd(MessageRepository stored) {
      this.stored = stored;
    }

    @Override
    public void add(Message message) {
      sendTheArmedRequest();
      stored.add(message);
    }

    @Override
    public void lockConversation(UUID conversationId) {
      atTheLock.complete(null);
      stored.lockConversation(conversationId);
    }

    @Override
    public Optional<ListedMessage> find(UUID conversationId, UUID messageId) {
      return stored.find(conversationId, messageId);
    }

    @Override
    public MessagePage list(UUID conversationId, MessageCursor cursor, int size) {
      return stored.list(conversationId, cursor, size);
    }
  }
}
