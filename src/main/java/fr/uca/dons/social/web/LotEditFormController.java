package fr.uca.dons.social.web;

import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.BelowSection;
import fr.uca.dons.shared.web.FormActions;
import fr.uca.dons.shared.web.PathPatterns;
import fr.uca.dons.shared.web.Section;
import fr.uca.dons.shared.web.SeeOther;
import fr.uca.dons.social.application.LotService;
import fr.uca.dons.social.application.LotService.EditableLot;
import fr.uca.dons.social.domain.Lot;
import fr.uca.dons.social.web.LotFormSubmission.Refused;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

@Controller
@BelowSection(Section.LOTS)
@RequestMapping("/lots/{lotId:" + PathPatterns.UUID + "}/form")
class LotEditFormController {

  private static final String ADD = "add";
  private static final String REMOVE = "remove";

  private final LotService lots;
  private final LotRefusals refusals;
  private final LotFormSubmission submission;
  private final MessageSource messages;

  LotEditFormController(
      LotService lots, LotRefusals refusals, LotFormSubmission submission, MessageSource messages) {
    this.lots = lots;
    this.refusals = refusals;
    this.submission = submission;
    this.messages = messages;
  }

  @GetMapping(produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView form(
      @PathVariable UUID lotId,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      HttpServletResponse response) {
    EditableLot editable =
        refusals.translate(() -> lots.findToEdit(user, lotId, List.of()), locale);
    return page(HttpStatus.OK, editable, List.of(), List.of(), locale, response);
  }

  @PostMapping(
      consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
      produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView submit(
      @PathVariable UUID lotId,
      @RequestParam String action,
      @RequestParam(required = false) Long version,
      @RequestParam(required = false) UUID listing,
      @RequestParam(defaultValue = "") List<UUID> listings,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      HttpServletResponse response) {
    return refusals.translate(
        () ->
            switch (action) {
              case ADD -> add(lotId, listings, user, locale, response);
              case REMOVE -> remove(lotId, required(listing), user, response);
              case FormActions.DELETE -> delete(lotId, required(version), user, locale, response);
              default -> throw new ErrorResponseException(HttpStatus.BAD_REQUEST);
            },
        locale);
  }

  private ModelAndView add(
      UUID lotId,
      List<UUID> listings,
      CurrentUser user,
      Locale locale,
      HttpServletResponse response) {
    Optional<Refused> refused =
        submission.save(
            new LotEditFormInput(listings),
            () -> {
              lots.addItems(user, lotId, listings);
              return LotFeatureLinks.lotOf(lotId);
            },
            response,
            locale);
    if (refused.isEmpty()) {
      // No view: the redirect has no body.
      return null;
    }
    EditableLot editable = lots.findToEdit(user, lotId, listings);
    return page(
        refused.get().status(), editable, listings, refused.get().messages(), locale, response);
  }

  private ModelAndView remove(
      UUID lotId, UUID listing, CurrentUser user, HttpServletResponse response) {
    lots.removeItem(user, lotId, listing);
    SeeOther.write(LotFeatureLinks.lotOf(lotId), response);
    // No view: the redirect has no body.
    return null;
  }

  private ModelAndView delete(
      UUID lotId, long version, CurrentUser user, Locale locale, HttpServletResponse response) {
    if (lots.deleteIfCurrent(user, lotId, version)) {
      SeeOther.write(LotFeatureLinks.lotsOf(user.id(), null), response);
      // No view: the redirect has no body.
      return null;
    }
    EditableLot editable = lots.findToEdit(user, lotId, List.of());
    String conflict = messages.getMessage("lot.delete.conflict", null, locale);
    return page(HttpStatus.CONFLICT, editable, List.of(), List.of(conflict), locale, response);
  }

  private static <T> T required(T field) {
    if (field == null) {
      throw new ErrorResponseException(HttpStatus.BAD_REQUEST);
    }
    return field;
  }

  private static ModelAndView page(
      HttpStatus status,
      EditableLot editable,
      List<UUID> checked,
      List<String> errors,
      Locale locale,
      HttpServletResponse response) {
    response.setStatus(status.value());
    // The page holds a CSRF token of one visitor: no cache may keep it.
    response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    response.setHeader(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag());
    Lot lot = editable.lot();
    LotEditFormView view =
        new LotEditFormView(
            LotFeatureLinks.editFormOf(lot.id()),
            LotFeatureLinks.lotOf(lot.id()),
            lot.version(),
            ADD,
            REMOVE,
            FormActions.DELETE,
            lot.items().stream().map(LotEditFormItem::of).toList(),
            LotChoice.of(editable.available(), checked),
            !errors.isEmpty(),
            errors);
    return new ModelAndView("social/lot-edit-form", Map.of("page", view));
  }
}
