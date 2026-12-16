package fr.uca.dons.messaging.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import fr.uca.dons.messaging.application.ConversationCursor;
import fr.uca.dons.shared.PageDirection;
import fr.uca.dons.shared.web.ConversationLinks;
import java.util.UUID;
import org.springframework.hateoas.Link;
import org.springframework.stereotype.Component;

@Component
class ConversationFeatureLinks implements ConversationLinks {

  @Override
  public Link toTheConversations(UUID userId) {
    return Link.of(conversationsOf(userId, null), "conversations");
  }

  /** An absent cursor adds no query parameter, so the first page is the collection itself. */
  static String conversationsOf(UUID userId, ConversationCursor cursor) {
    String after = null;
    String before = null;
    if (cursor != null && cursor.direction() == PageDirection.AFTER) {
      after = ConversationCursorToken.write(cursor);
    } else if (cursor != null) {
      before = ConversationCursorToken.write(cursor);
    }
    return linkTo(
            methodOn(UserConversationsController.class)
                .page(userId, after, before, null, null, null, null))
        .toUri()
        .toString();
  }

  static String conversationOf(UUID conversationId) {
    return linkTo(ConversationController.class, conversationId).toUri().toString();
  }

  static String conversationStart() {
    return linkTo(ConversationsController.class).toUri().toString();
  }
}
