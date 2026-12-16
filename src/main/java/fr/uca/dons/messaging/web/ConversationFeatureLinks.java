package fr.uca.dons.messaging.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import fr.uca.dons.messaging.application.ConversationCursor;
import fr.uca.dons.messaging.domain.Subject;
import fr.uca.dons.shared.web.ConversationLinks;
import fr.uca.dons.shared.web.PageLinks;
import java.util.UUID;
import org.springframework.hateoas.Link;
import org.springframework.stereotype.Component;

@Component
class ConversationFeatureLinks implements ConversationLinks {

  @Override
  public Link toTheConversations(UUID userId) {
    return Link.of(conversationsOf(userId, null), "conversations");
  }

  @Override
  public String toTheFormAboutListing(UUID listingId) {
    return formAbout(listingId, null);
  }

  @Override
  public String toTheFormAboutLot(UUID lotId) {
    return formAbout(null, lotId);
  }

  static String formAbout(Subject subject) {
    return switch (subject) {
      case Subject.OfListing about -> formAbout(about.listingId(), null);
      case Subject.OfLot about -> formAbout(null, about.lotId());
    };
  }

  private static String formAbout(UUID listingId, UUID lotId) {
    return linkTo(
            methodOn(ConversationCreateFormController.class)
                .form(listingId, lotId, null, null, null))
        .toUri()
        .toString();
  }

  static String conversationsOf(UUID userId, ConversationCursor cursor) {
    return PageLinks.addressOf(
        cursor,
        ConversationCursor::direction,
        ConversationCursorToken::write,
        (after, before) ->
            linkTo(
                    methodOn(UserConversationsController.class)
                        .page(userId, after, before, null, null, null, null))
                .toUri()
                .toString());
  }

  static String conversationOf(UUID conversationId) {
    return linkTo(ConversationController.class, conversationId).toUri().toString();
  }

  static String conversationStart() {
    return linkTo(ConversationsController.class).toUri().toString();
  }
}
