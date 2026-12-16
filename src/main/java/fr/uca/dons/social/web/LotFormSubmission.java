package fr.uca.dons.social.web;

import fr.uca.dons.shared.web.BrokenRules;
import fr.uca.dons.shared.web.BrokenRules.BrokenRule;
import fr.uca.dons.shared.web.InputValidation;
import fr.uca.dons.shared.web.SeeOther;
import fr.uca.dons.social.application.LotRefusal;
import fr.uca.dons.social.application.UnknownListings;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Supplier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.validation.BindingResult;

/** The listings checked on a form of a lot: the create form and the edit form refuse them alike. */
@Component
class LotFormSubmission {

  /** The status and the messages of the form that the user gets back. */
  record Refused(HttpStatus status, List<String> messages) {}

  private final LotRefusals refusals;
  private final InputValidation inputValidation;
  private final BrokenRules brokenRules;

  LotFormSubmission(
      LotRefusals refusals, InputValidation inputValidation, BrokenRules brokenRules) {
    this.refusals = refusals;
    this.inputValidation = inputValidation;
    this.brokenRules = brokenRules;
  }

  /**
   * Redirects to the URL that the write gives, or tells why the listings are refused.
   *
   * @param input a record whose component {@code listings} holds the checked ids
   */
  Optional<Refused> save(
      Object input, Supplier<String> write, HttpServletResponse response, Locale locale) {
    BindingResult binding = inputValidation.validate(input);
    if (!binding.hasErrors()) {
      try {
        SeeOther.write(write.get(), response);
        return Optional.empty();
      } catch (UnknownListings unknown) {
        binding.rejectValue("listings", "Unavailable");
      } catch (LotRefusal.Conflict conflict) {
        return Optional.of(
            new Refused(HttpStatus.CONFLICT, List.of(refusals.textOf(conflict, locale))));
      }
    }
    List<String> messages =
        brokenRules.of(binding, locale).stream().map(BrokenRule::message).toList();
    return Optional.of(new Refused(HttpStatus.UNPROCESSABLE_CONTENT, messages));
  }
}
