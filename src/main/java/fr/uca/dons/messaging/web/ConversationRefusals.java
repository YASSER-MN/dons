package fr.uca.dons.messaging.web;

import fr.uca.dons.messaging.application.ConversationRefusal;
import fr.uca.dons.messaging.application.ConversationService;
import fr.uca.dons.messaging.domain.Subject;
import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.ProblemTypes;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Supplier;
import org.springframework.context.MessageSource;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.ErrorResponseException;

@Component
class ConversationRefusals {

  private static final String EXISTING = "conversation-exists";

  private final ConversationService conversations;
  private final ProblemTypes problemTypes;
  private final MessageSource messages;

  ConversationRefusals(
      ConversationService conversations, ProblemTypes problemTypes, MessageSource messages) {
    this.conversations = conversations;
    this.problemTypes = problemTypes;
    this.messages = messages;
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

  /**
   * An existing conversation is no error of the page: the form leads to it, so its refusal stays
   * for the caller.
   */
  <T> T translateForm(Supplier<T> answer, Locale locale) {
    try {
      return answer.get();
    } catch (ConversationRefusal.NotFound notFound) {
      throw new ErrorResponseException(HttpStatus.NOT_FOUND);
    } catch (ConversationRefusal.DeletedListing deleted) {
      throw new ErrorResponseException(HttpStatus.GONE);
    } catch (ConversationRefusal.OwnSubject own) {
      throw new ErrorResponseException(HttpStatus.FORBIDDEN);
    } catch (ConversationRefusal.GivenListing given) {
      throw problemTypes.conflict(ProblemTypes.GIVEN_LISTING, locale);
    }
  }

  /** The page of the type "given-listing" also covers lots: the form has its own text. */
  String textOf(ConversationRefusal.Conflict conflict, Locale locale) {
    return switch (conflict) {
      case ConversationRefusal.AlreadyExists exists -> problemTypes.textOf(EXISTING, locale);
      case ConversationRefusal.GivenListing given ->
          messages.getMessage("conversation.form.givenListing", null, locale);
    };
  }

  /** Empty when no conversation refuses this one, or when the lot was deleted meanwhile. */
  Optional<String> findExisting(CurrentUser user, Subject subject) {
    return conversations.findExisting(user, subject).map(ConversationFeatureLinks::conversationOf);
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
    ErrorResponseException conflict = problemTypes.conflict(EXISTING, locale);
    findExisting(user, subject)
        .map(url -> Link.of(url, IanaLinkRelations.RELATED))
        .ifPresent(link -> conflict.getHeaders().add(HttpHeaders.LINK, link.toString()));
    return conflict;
  }
}
