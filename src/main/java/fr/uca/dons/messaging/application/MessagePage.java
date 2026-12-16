package fr.uca.dons.messaging.application;

import java.util.List;

/** One page of messages, the newest first, and whether messages follow and precede it. */
public record MessagePage(List<ListedMessage> messages, boolean hasNext, boolean hasPrevious) {

  public MessagePage {
    messages = List.copyOf(messages);
  }
}
