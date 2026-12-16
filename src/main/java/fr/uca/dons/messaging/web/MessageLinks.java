package fr.uca.dons.messaging.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import fr.uca.dons.messaging.application.MessageCursor;
import fr.uca.dons.shared.web.PageLinks;
import java.util.UUID;

final class MessageLinks {

  private MessageLinks() {}

  static String messagesOf(UUID conversationId, MessageCursor cursor) {
    return PageLinks.addressOf(
        cursor,
        MessageCursor::direction,
        MessageCursorToken::write,
        (after, before) ->
            linkTo(
                    methodOn(MessagesController.class)
                        .page(conversationId, after, before, null, null, null, null))
                .toUri()
                .toString());
  }

  static String messageOf(UUID conversationId, UUID messageId) {
    return linkTo(MessageController.class, conversationId, messageId).toUri().toString();
  }

  static String formOf(UUID conversationId) {
    return linkTo(MessageCreateFormController.class, conversationId).toUri().toString();
  }
}
