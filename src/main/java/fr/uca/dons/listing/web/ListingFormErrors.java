package fr.uca.dons.listing.web;

import fr.uca.dons.shared.web.BrokenRules;
import fr.uca.dons.shared.web.BrokenRules.BrokenRule;
import fr.uca.dons.shared.web.InputValidation;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;
import org.springframework.validation.BindingResult;

/** The messages of a listing form: the rules of the form record, then those of its JSON twin. */
@Component
class ListingFormErrors {

  private final InputValidation validation;
  private final BrokenRules brokenRules;

  ListingFormErrors(InputValidation validation, BrokenRules brokenRules) {
    this.validation = validation;
    this.brokenRules = brokenRules;
  }

  /** A keyword text over its limit is never split, so the twin is then not validated. */
  List<String> of(Object form, Supplier<Object> twin, Locale locale) {
    BindingResult formBinding = validation.validate(form);
    List<BrokenRule> rules =
        formBinding.hasFieldErrors("keywords")
            ? brokenRules.of(formBinding, locale)
            : brokenRules.of(formBinding, validation.validate(twin.get()), locale);
    return rules.stream().map(BrokenRule::message).toList();
  }
}
