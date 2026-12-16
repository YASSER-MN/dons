package fr.uca.dons.social.web;

import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.PathPatterns;
import fr.uca.dons.shared.web.Representations;
import fr.uca.dons.social.application.LotService;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.core.io.InputStreamResource;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.context.request.NativeWebRequest;

/** One item of a lot: the pair of that lot and one listing. */
@Controller
@RequestMapping(
    "/lots/{lotId:"
        + PathPatterns.UUID
        + "}/"
        + LotItemController.ITEMS
        + "/{listingId:"
        + PathPatterns.UUID
        + "}")
class LotItemController {

  static final String ITEMS = "items";

  private final LotService lots;
  private final LotRefusals refusals;
  private final LotModelAssembler assembler;
  private final Representations representations;

  LotItemController(
      LotService lots,
      LotRefusals refusals,
      LotModelAssembler assembler,
      Representations representations) {
    this.lots = lots;
    this.refusals = refusals;
    this.assembler = assembler;
    this.representations = representations;
  }

  @GetMapping(
      produces = {
        MediaTypes.HAL_FORMS_JSON_VALUE,
        MediaTypes.HAL_JSON_VALUE,
        MediaType.APPLICATION_JSON_VALUE
      })
  ResponseEntity<EntityModel<LotItemView>> show(
      @PathVariable UUID lotId,
      @PathVariable UUID listingId,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request)
      throws HttpMediaTypeNotAcceptableException {
    LotService.FoundItem found =
        refusals.translate(() -> lots.findItem(user, lotId, listingId), locale);
    MediaType selected = representations.selectBeside(request, found.removable(), List.of());
    LotItemView view = assembler.toItemView(lotId, found.item());
    return Representations.describePrivateWithNoPage(
            ResponseEntity.ok(), locale, view.self(), selected, found.removable())
        .body(assembler.toItemModel(lotId, view, found.removable()));
  }

  /**
   * The pair is the whole state, so an optional JSON body is taken and never read. {@link
   * FavoriteController#add} gives the reason for the type of that parameter.
   */
  @PutMapping(
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = {
        MediaTypes.HAL_FORMS_JSON_VALUE,
        MediaTypes.HAL_JSON_VALUE,
        MediaType.APPLICATION_JSON_VALUE
      })
  ResponseEntity<EntityModel<LotItemView>> add(
      @PathVariable UUID lotId,
      @PathVariable UUID listingId,
      @RequestBody(required = false) InputStreamResource ignored,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request)
      throws HttpMediaTypeNotAcceptableException {
    MediaType selected = representations.selectBeside(request, true, List.of());
    LotService.AddedItem added =
        refusals.translate(() -> lots.addItem(user, lotId, listingId), locale);
    LotItemView view = assembler.toItemView(lotId, added.item());
    ResponseEntity.BodyBuilder answer =
        added.created()
            ? ResponseEntity.created(URI.create(view.self()))
            : ResponseEntity.ok().header(HttpHeaders.CONTENT_LOCATION, view.self());
    return Representations.describePrivateWithNoPage(answer, locale, view.self(), selected, true)
        .body(assembler.toItemModel(lotId, view, true));
  }

  @DeleteMapping
  ResponseEntity<Void> remove(
      @PathVariable UUID lotId,
      @PathVariable UUID listingId,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale) {
    refusals.perform(() -> lots.removeItem(user, lotId, listingId), locale);
    return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
  }
}
