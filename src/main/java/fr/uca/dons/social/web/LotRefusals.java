package fr.uca.dons.social.web;

import fr.uca.dons.shared.web.ProblemTypes;
import fr.uca.dons.social.application.LotRefusal;
import java.util.Locale;
import java.util.function.Supplier;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.ErrorResponseException;

@Component
class LotRefusals {

  private final ProblemTypes problemTypes;
  private final MessageSource messages;

  LotRefusals(ProblemTypes problemTypes, MessageSource messages) {
    this.problemTypes = problemTypes;
    this.messages = messages;
  }

  <T> T translate(Supplier<T> action, Locale locale) {
    try {
      return action.get();
    } catch (LotRefusal refusal) {
      throw toResponse(refusal, locale);
    }
  }

  void perform(Runnable write, Locale locale) {
    translate(
        () -> {
          write.run();
          return write;
        },
        locale);
  }

  /**
   * The page of the type "given-listing" also covers conversations: a lot form has its own text.
   */
  String textOf(LotRefusal.Conflict conflict, Locale locale) {
    return switch (conflict) {
      case LotRefusal.OtherDonor otherDonor -> problemTypes.textOf(codeOf(conflict), locale);
      case LotRefusal.GivenListing givenListing ->
          messages.getMessage("lot.form.givenListing", null, locale);
    };
  }

  private ErrorResponseException toResponse(LotRefusal refusal, Locale locale) {
    return switch (refusal) {
      case LotRefusal.NotFound notFound -> new ErrorResponseException(HttpStatus.NOT_FOUND);
      case LotRefusal.NotTheCreator notTheCreator ->
          new ErrorResponseException(HttpStatus.FORBIDDEN);
      case LotRefusal.Conflict conflict -> problemTypes.conflict(codeOf(conflict), locale);
    };
  }

  private static String codeOf(LotRefusal.Conflict conflict) {
    return switch (conflict) {
      case LotRefusal.OtherDonor otherDonor -> "other-donor";
      case LotRefusal.GivenListing givenListing -> ProblemTypes.GIVEN_LISTING;
    };
  }
}
