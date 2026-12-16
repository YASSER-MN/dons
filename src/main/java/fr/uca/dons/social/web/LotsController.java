package fr.uca.dons.social.web;

import static fr.uca.dons.shared.PageDirection.AFTER;
import static fr.uca.dons.shared.PageDirection.BEFORE;

import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.PageDirection;
import fr.uca.dons.shared.web.Created;
import fr.uca.dons.shared.web.Credentials;
import fr.uca.dons.shared.web.InputRecordMetadata;
import fr.uca.dons.shared.web.InputValidation;
import fr.uca.dons.shared.web.Pagination;
import fr.uca.dons.shared.web.PathPatterns;
import fr.uca.dons.shared.web.RepresentationHeaders;
import fr.uca.dons.shared.web.Representations;
import fr.uca.dons.shared.web.Validators;
import fr.uca.dons.social.application.LotCursor;
import fr.uca.dons.social.application.LotPage;
import fr.uca.dons.social.application.LotService;
import fr.uca.dons.social.application.UnknownListings;
import fr.uca.dons.social.domain.Lot;
import jakarta.servlet.http.HttpServletResponse;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.mediatype.Affordances;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.servlet.ModelAndView;

@Controller
@RequestMapping("/users/{id:" + PathPatterns.UUID + "}/lots")
class LotsController {

  private final LotService lots;
  private final LotRefusals refusals;
  private final LotModelAssembler assembler;
  private final Representations representations;
  private final Validators validators;
  private final InputValidation inputValidation;

  LotsController(
      LotService lots,
      LotRefusals refusals,
      LotModelAssembler assembler,
      Representations representations,
      Validators validators,
      InputValidation inputValidation) {
    this.lots = lots;
    this.refusals = refusals;
    this.assembler = assembler;
    this.representations = representations;
    this.validators = validators;
    this.inputValidation = inputValidation;
  }

  @GetMapping(produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView page(
      @PathVariable UUID id,
      @RequestParam(required = false) String after,
      @RequestParam(required = false) String before,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request,
      HttpServletResponse response) {
    LotCursor cursor = LotCursorToken.read(after, before);
    LotPage page =
        refusals.translate(() -> lots.list(user, id, cursor, Pagination.PAGE_SIZE), locale);
    String self = LotFeatureLinks.lotsOf(id, cursor);
    LotsPageView view =
        new LotsPageView(
            self, LotFeatureLinks.createFormOf(id, null), pagination(id, page), views(page, user));
    RepresentationHeaders.describe(
        response, locale, Credentials.PRIVATE_POLICY, self, MediaTypes.HAL_FORMS_JSON_VALUE);
    if (request.checkNotModified(validators.weak(0, view, MediaType.TEXT_HTML, locale))) {
      return null;
    }
    return new ModelAndView("social/lots", Map.of("page", view));
  }

  /** A collection carries no version of its own: its tag holds 0. Only the owner reads it. */
  @GetMapping(
      produces = {
        MediaTypes.HAL_FORMS_JSON_VALUE,
        MediaTypes.HAL_JSON_VALUE,
        MediaType.APPLICATION_JSON_VALUE
      })
  ResponseEntity<CollectionModel<RepresentationModel<EntityModel<LotView>>>> list(
      @PathVariable UUID id,
      @RequestParam(required = false) String after,
      @RequestParam(required = false) String before,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request,
      HttpServletResponse response)
      throws HttpMediaTypeNotAcceptableException {
    MediaType selected = representations.selectBeside(request, true, List.of(MediaType.TEXT_HTML));
    LotCursor cursor = LotCursorToken.read(after, before);
    LotPage page =
        refusals.translate(() -> lots.list(user, id, cursor, Pagination.PAGE_SIZE), locale);
    String self = LotFeatureLinks.lotsOf(id, cursor);
    LotsView view = new LotsView(self, pagination(id, page), views(page, user));
    RepresentationHeaders.describe(
        response, locale, Credentials.PRIVATE_POLICY, self, MediaType.TEXT_HTML_VALUE);
    if (request.checkNotModified(validators.strong(0, view, selected, locale))) {
      return null;
    }
    List<Link> links = new ArrayList<>(List.of(withTheCreateTemplate(Link.of(self), id)));
    links.addAll(view.pagination().links());
    return ResponseEntity.ok()
        .contentType(selected)
        .body(
            CollectionModel.of(
                view.items().stream().map(assembler::toEmbeddedModel).toList(), links));
  }

  @PostMapping(
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = {
        MediaTypes.HAL_FORMS_JSON_VALUE,
        MediaTypes.HAL_JSON_VALUE,
        MediaType.APPLICATION_JSON_VALUE
      })
  ResponseEntity<RepresentationModel<EntityModel<LotView>>> create(
      @PathVariable UUID id,
      @RequestBody LotInput input,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request)
      throws HttpMediaTypeNotAcceptableException, MethodArgumentNotValidException {
    MediaType selected = representations.selectBeside(request, true, List.of(MediaType.TEXT_HTML));
    BindingResult binding = inputValidation.validate(input);
    inputValidation.requireNoErrors(binding, request);
    Lot lot;
    try {
      lot = refusals.translate(() -> lots.create(user, id, input.listings()), locale);
    } catch (UnknownListings unknown) {
      unknown
          .positions()
          .forEach(position -> binding.rejectValue("listings[" + position + "]", "Unknown"));
      throw inputValidation.refusal(binding, request);
    }
    LotView view = assembler.toView(lot, user);
    return Created.of(
            URI.create(view.self()),
            selected,
            validators.strong(lot.version(), view, selected, locale),
            locale)
        .body(assembler.toModel(view));
  }

  private List<LotView> views(LotPage page, CurrentUser viewer) {
    return page.lots().stream().map(lot -> assembler.toView(lot, viewer)).toList();
  }

  /** A later page has its cursor in its own URL, so the template names the first page. */
  private static Link withTheCreateTemplate(Link self, UUID id) {
    return Affordances.of(self)
        .afford(HttpMethod.POST)
        .withInput(InputRecordMetadata.of(LotInput.class))
        .withInputMediaType(MediaType.APPLICATION_JSON)
        .withTarget(Link.of(LotFeatureLinks.lotsOf(id, null)))
        .toLink();
  }

  private static Pagination pagination(UUID id, LotPage page) {
    List<String> prev =
        page.hasPrevious()
            ? List.of(LotFeatureLinks.lotsOf(id, edge(page.lots().getFirst(), BEFORE)))
            : List.of();
    List<String> next =
        page.hasNext()
            ? List.of(LotFeatureLinks.lotsOf(id, edge(page.lots().getLast(), AFTER)))
            : List.of();
    return Pagination.of(prev, next);
  }

  /** The values come from the database, so the next query compares with the stored instant. */
  private static LotCursor edge(Lot lot, PageDirection direction) {
    return new LotCursor(lot.createdAt(), lot.id(), direction);
  }
}
