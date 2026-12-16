package fr.uca.dons.messaging.application;

import java.util.List;

/**
 * One page of conversations, the one with the newest message first, and whether conversations
 * follow and precede it.
 */
public record ConversationPage(
    List<ListedConversation> conversations, boolean hasNext, boolean hasPrevious) {

  public ConversationPage {
    conversations = List.copyOf(conversations);
  }
}
