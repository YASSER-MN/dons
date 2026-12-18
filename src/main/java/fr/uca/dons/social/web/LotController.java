package fr.uca.dons.social.web;

import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.BelowSection;
import fr.uca.dons.shared.web.Credentials;
import fr.uca.dons.shared.web.PathPatterns;
import fr.uca.dons.shared.web.RepresentationHeaders;
import fr.uca.dons.shared.web.Representations;
import fr.uca.dons.shared.web.Section;
import fr.uca.dons.shared.web.Validators;
import fr.uca.dons.social.application.LotService;
import fr.uca.dons.social.domain.Lot;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.RepresentationModel;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.servlet.ModelAndView;

@Controller
@BelowSection(Section.LOTS)
@RequestMapping("/lots/{lotId:" + PathPatterns.UUID + "}")
class LotController {

  private final LotService lots;
  private final LotRefusals refusals;
  private final LotModelAssembler assembler;
  private final Representations representations;
  private final Validators validators;

  LotController(
      LotService lots,
      LotRefusals refusals,
      LotModelAssembler assembler,
      Representations representations,
      Validators validators) {
    this.lots = lots;
    this.refusals = refusals;
    this.assembler = assembler;
    this.representations = representations;
    this.validators = validators;
  }

  @GetMapping(produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView page(
      @PathVariable UUID lotId,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request,
      HttpServletResponse response) {
    Lot lot = refusals.translate(() -> lots.find(user, lotId), locale);
    LotView view = assembler.toView(lot, user);
    RepresentationHeaders.describe(
        response, locale, Credentials.PRIVATE_POLICY, view.self(), view.alternateType());
    LotPageView page = assembler.toPageView(view);
    if (request.checkNotModified(validators.page(lot.version(), page, locale, user))) {
      return null;
    }
    return new ModelAndView("social/lot", Map.of("page", page));
  }

  @GetMapping(
      produces = {
        MediaTypes.HAL_FORMS_JSON_VALUE,
        MediaTypes.HAL_JSON_VALUE,
        MediaType.APPLICATION_JSON_VALUE
      })
  ResponseEntity<RepresentationModel<EntityModel<LotView>>> show(
      @PathVariable UUID lotId,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request,
      HttpServletResponse response)
      throws HttpMediaTypeNotAcceptableException {
    Lot lot = refusals.translate(() -> lots.find(user, lotId), locale);
    LotView view = assembler.toView(lot, user);
    MediaType selected =
        representations.selectBeside(request, view.hasTemplates(), List.of(MediaType.TEXT_HTML));
    RepresentationHeaders.describe(
        response, locale, Credentials.PRIVATE_POLICY, view.self(), MediaType.TEXT_HTML_VALUE);
    if (request.checkNotModified(validators.strong(lot.version(), view, selected, locale))) {
      return null;
    }
    return ResponseEntity.ok().contentType(selected).body(assembler.toModel(view));
  }

  /** No entity tag: the target has no representation left (RFC 9110, section 8.8.3). */
  @DeleteMapping
  ResponseEntity<Void> delete(
      @PathVariable UUID lotId,
      @RequestHeader HttpHeaders requestHeaders,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale) {
    Lot lot = refusals.translate(() -> lots.findForTheCreator(user, lotId), locale);
    Validators.requireTagMatch(requestHeaders, lot.version());
    lots.delete(lot);
    return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
  }
}
