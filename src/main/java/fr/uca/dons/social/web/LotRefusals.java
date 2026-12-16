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

  private ErrorResponseException toResponse(LotRefusal refusal, Locale locale) {
    return switch (refusal) {
      case LotRefusal.NotFound notFound -> new ErrorResponseException(HttpStatus.NOT_FOUND);
      case LotRefusal.NotTheCreator notTheCreator ->
          new ErrorResponseException(HttpStatus.FORBIDDEN);
      case LotRefusal.OtherDonor otherDonor -> conflict("other-donor", locale);
      case LotRefusal.GivenListing givenListing -> conflict("given-listing", locale);
    };
  }

  private ErrorResponseException conflict(String code, Locale locale) {
    return new ErrorResponseException(
        HttpStatus.CONFLICT, problemTypes.of(HttpStatus.CONFLICT, code, locale), null);
  }
}
