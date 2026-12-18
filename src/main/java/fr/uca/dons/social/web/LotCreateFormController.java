package fr.uca.dons.social.web;

import fr.uca.dons.listing.application.AvailableListing;
import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.BelowSection;
import fr.uca.dons.shared.web.PathPatterns;
import fr.uca.dons.shared.web.Section;
import fr.uca.dons.social.application.LotService;
import fr.uca.dons.social.web.LotFormSubmission.Refused;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

@Controller
@BelowSection(Section.LOTS)
@RequestMapping("/users/{id:" + PathPatterns.UUID + "}/lots/form")
class LotCreateFormController {

  private final LotService lots;
  private final LotRefusals refusals;
  private final LotFormSubmission submission;

  LotCreateFormController(LotService lots, LotRefusals refusals, LotFormSubmission submission) {
    this.lots = lots;
    this.refusals = refusals;
    this.submission = submission;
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
    List<LotChoice> choices = LotChoice.of(available, Stream.ofNullable(listing).toList());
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
    return refusals.translate(() -> create(id, listing, listings, user, locale, response), locale);
  }

  private ModelAndView create(
      UUID id,
      UUID listing,
      List<UUID> listings,
      CurrentUser user,
      Locale locale,
      HttpServletResponse response) {
    Optional<Refused> refused =
        submission.save(
            new LotInput(listings),
            () -> LotFeatureLinks.lotOf(lots.create(user, id, listings).id()),
            response,
            locale);
    if (refused.isEmpty()) {
      // No view: the redirect has no body.
      return null;
    }
    List<LotChoice> choices =
        LotChoice.of(lots.findChoicesAgain(user, id, listing, listings), listings);
    return page(
        refused.get().status(), id, listing, choices, refused.get().messages(), locale, response);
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
            LotFeatureLinks.createFormOf(id, listing),
            LotFeatureLinks.lotsOf(id, null),
            choices,
            !errors.isEmpty(),
            errors);
    return new ModelAndView("social/lot-create-form", Map.of("page", view));
  }
}
