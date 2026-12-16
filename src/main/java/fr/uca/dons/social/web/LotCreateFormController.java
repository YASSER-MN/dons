package fr.uca.dons.social.web;

import fr.uca.dons.listing.application.AvailableListing;
import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.BrokenRules;
import fr.uca.dons.shared.web.BrokenRules.BrokenRule;
import fr.uca.dons.shared.web.InputValidation;
import fr.uca.dons.shared.web.PathPatterns;
import fr.uca.dons.shared.web.SeeOther;
import fr.uca.dons.social.application.LotService;
import fr.uca.dons.social.application.UnknownListings;
import fr.uca.dons.social.domain.Lot;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

@Controller
@RequestMapping("/users/{id:" + PathPatterns.UUID + "}/lots/form")
class LotCreateFormController {

  private final LotService lots;
  private final LotRefusals refusals;
  private final InputValidation inputValidation;
  private final BrokenRules brokenRules;

  LotCreateFormController(
      LotService lots,
      LotRefusals refusals,
      InputValidation inputValidation,
      BrokenRules brokenRules) {
    this.lots = lots;
    this.refusals = refusals;
    this.inputValidation = inputValidation;
    this.brokenRules = brokenRules;
  }

  @GetMapping(produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView form(
      @PathVariable UUID id,
      @RequestParam(required = false) UUID listing,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      HttpServletResponse response) {
    List<AvailableListing> available =
        refusals.translate(() -> lots.findChoices(user, id, listing), locale);
    List<LotChoice> choices = choices(available, Stream.ofNullable(listing).toList());
    return page(HttpStatus.OK, id, listing, choices, List.of(), locale, response);
  }

  /**
   * The checked listings are no component of a form record: the binder answers 500 to a name such
   * as {@code listings[a]} for a list in a record.
   */
  @PostMapping(
      consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
      produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView submit(
      @PathVariable UUID id,
      @RequestParam(required = false) UUID listing,
      @RequestParam(defaultValue = "") List<UUID> listings,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      HttpServletResponse response) {
    BindingResult binding = inputValidation.validate(new LotInput(listings));
    if (!binding.hasErrors()) {
      try {
        Lot lot = refusals.translate(() -> lots.create(user, id, listings), locale);
        SeeOther.write(LotFeatureLinks.lotOf(lot.id()), response);
        // No view: the redirect has no body.
        return null;
      } catch (UnknownListings unknown) {
        binding.rejectValue("listings", "Unavailable");
      }
    }
    List<AvailableListing> available =
        refusals.translate(() -> lots.findChoicesAgain(user, id, listing, listings), locale);
    List<String> errors =
        brokenRules.of(binding, locale).stream().map(BrokenRule::message).toList();
    return page(
        HttpStatus.UNPROCESSABLE_CONTENT,
        id,
        listing,
        choices(available, listings),
        errors,
        locale,
        response);
  }

  private static List<LotChoice> choices(List<AvailableListing> available, List<UUID> checked) {
    return available.stream()
        .map(choice ->
            new LotChoice(choice.id().toString(), choice.title(), checked.contains(choice.id())))
        .toList();
  }

  private static ModelAndView page(
      HttpStatus status,
      UUID id,
      UUID listing,
      List<LotChoice> choices,
      List<String> errors,
      Locale locale,
      HttpServletResponse response) {
    response.setStatus(status.value());
    // The page holds a CSRF token of one visitor: no cache may keep it.
    response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    response.setHeader(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag());
    LotCreateFormView view =
        new LotCreateFormView(
            LotFeatureLinks.createFormOf(id, listing), choices, !errors.isEmpty(), errors);
    return new ModelAndView("social/lot-create-form", Map.of("page", view));
  }
}
