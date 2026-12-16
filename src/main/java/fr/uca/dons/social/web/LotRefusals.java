package fr.uca.dons.social.web;

import fr.uca.dons.shared.web.ProblemTypes;
import fr.uca.dons.social.application.LotRefusal;
import java.util.Locale;
import java.util.function.Supplier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.ErrorResponseException;

@Component
class LotRefusals {

  private final ProblemTypes problemTypes;

  LotRefusals(ProblemTypes problemTypes) {
    this.problemTypes = problemTypes;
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

  String textOf(LotRefusal.Conflict conflict, Locale locale) {
    return problemTypes.textOf(codeOf(conflict), locale);
  }

  private ErrorResponseException toResponse(LotRefusal refusal, Locale locale) {
    return switch (refusal) {
      case LotRefusal.NotFound notFound -> new ErrorResponseException(HttpStatus.NOT_FOUND);
      case LotRefusal.NotTheCreator notTheCreator ->
          new ErrorResponseException(HttpStatus.FORBIDDEN);
      case LotRefusal.Conflict conflict ->
          new ErrorResponseException(
              HttpStatus.CONFLICT,
              problemTypes.of(HttpStatus.CONFLICT, codeOf(conflict), locale),
              null);
    };
  }

  private static String codeOf(LotRefusal.Conflict conflict) {
    return switch (conflict) {
      case LotRefusal.OtherDonor otherDonor -> "other-donor";
      case LotRefusal.GivenListing givenListing -> "given-listing";
    };
  }
}
