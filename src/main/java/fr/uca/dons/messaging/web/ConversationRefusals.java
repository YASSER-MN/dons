package fr.uca.dons.messaging.web;

import fr.uca.dons.messaging.application.ConversationRefusal;
import fr.uca.dons.messaging.application.ConversationService;
import fr.uca.dons.messaging.domain.Subject;
import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.ProblemTypes;
import java.util.Locale;
import java.util.function.Supplier;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.ErrorResponseException;

@Component
class ConversationRefusals {

  private final ConversationService conversations;
  private final ProblemTypes problemTypes;

  ConversationRefusals(ConversationService conversations, ProblemTypes problemTypes) {
    this.conversations = conversations;
    this.problemTypes = problemTypes;
  }

  <T> T translateStart(Supplier<T> start, CurrentUser user, Subject subject, Locale locale) {
    try {
      return start.get();
    } catch (ConversationRefusal.Conflict conflict) {
      throw switch (conflict) {
        case ConversationRefusal.AlreadyExists exists ->
            leadingToTheExistingOne(user, subject, locale);
        case ConversationRefusal.GivenListing given ->
            problemTypes.conflict(ProblemTypes.GIVEN_LISTING, locale);
      };
    }
  }

  <T> T translateRead(Supplier<T> read) {
    try {
      return read.get();
    } catch (ConversationRefusal.NotFound notFound) {
      throw new ErrorResponseException(HttpStatus.NOT_FOUND);
    }
  }

  /** The relation "related" (RFC 4287, section 4.2.7.2) in a Link header (RFC 8288). */
  private ErrorResponseException leadingToTheExistingOne(
      CurrentUser user, Subject subject, Locale locale) {
    ErrorResponseException conflict = problemTypes.conflict("conversation-exists", locale);
    conversations
        .findExisting(user, subject)
        .map(id -> Link.of(ConversationFeatureLinks.conversationOf(id), IanaLinkRelations.RELATED))
        .ifPresent(link -> conflict.getHeaders().add(HttpHeaders.LINK, link.toString()));
    return conflict;
  }
}
