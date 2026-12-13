package fr.uca.dons.listing.web;

import static fr.uca.dons.listing.web.ListingRefusals.lookUp;

import fr.uca.dons.listing.application.ListingService;
import fr.uca.dons.listing.domain.Listing;
import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.Credentials;
import fr.uca.dons.shared.web.InputValidation;
import fr.uca.dons.shared.web.MergePatch;
import fr.uca.dons.shared.web.PathPatterns;
import fr.uca.dons.shared.web.RepresentationHeaders;
import fr.uca.dons.shared.web.Representations;
import fr.uca.dons.shared.web.Validators;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.servlet.ModelAndView;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Controller
class ListingController {

  private static final String CACHE_POLICY = "public, max-age=60, s-maxage=60";

  private final ListingService listings;
  private final ListingModelAssembler assembler;
  private final Representations representations;
  private final Validators validators;
  private final InputValidation inputValidation;
  private final JsonMapper mapper;

  ListingController(
      ListingService listings,
      ListingModelAssembler assembler,
      Representations representations,
      Validators validators,
      InputValidation inputValidation,
      JsonMapper mapper) {
    this.listings = listings;
    this.assembler = assembler;
    this.representations = representations;
    this.validators = validators;
    this.inputValidation = inputValidation;
    this.mapper = mapper;
  }

  /** A ModelAndView: the link builder cannot record a call of a method that returns a String. */
  @GetMapping(
      path = "/listings/{id:" + PathPatterns.UUID + "}",
      produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView page(
      @PathVariable UUID id,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request,
      HttpServletRequest servletRequest,
      HttpServletResponse response) {
    Listing listing = lookUp(() -> listings.find(id));
    ListingView view = assembler.toView(listing, isDonor(user, listing), user);
    RepresentationHeaders.describe(
        response,
        locale,
        Credentials.cachePolicy(servletRequest, CACHE_POLICY),
        view.self(),
        view.alternateType());
    if (isNotModified(
        request,
        validators.weak(listing.version(), view, MediaType.TEXT_HTML, locale),
        listing,
        user)) {
      return null;
    }
    return new ModelAndView("listing/show", Map.of("page", view));
  }

  @GetMapping(
      path = "/listings/{id:" + PathPatterns.UUID + "}",
      produces = {
        MediaTypes.HAL_FORMS_JSON_VALUE,
        MediaTypes.HAL_JSON_VALUE,
        MediaType.APPLICATION_JSON_VALUE
      })
  ResponseEntity<EntityModel<ListingView>> show(
      @PathVariable UUID id,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request,
      HttpServletRequest servletRequest,
      HttpServletResponse response)
      throws HttpMediaTypeNotAcceptableException {
    Listing listing = lookUp(() -> listings.find(id));
    EntityModel<ListingView> model = assembler.toModel(listing, isDonor(user, listing), user);
    boolean hasTemplates = model.getContent().hasTemplates();
    MediaType selected =
        representations.selectBeside(request, hasTemplates, List.of(MediaType.TEXT_HTML));
    RepresentationHeaders.describe(
        response,
        locale,
        Credentials.cachePolicy(servletRequest, CACHE_POLICY),
        model.getContent().self(),
        MediaType.TEXT_HTML_VALUE);
    if (isNotModified(
        request,
        validators.strong(listing.version(), model.getContent(), selected, locale),
        listing,
        user)) {
      return null;
    }
    return ResponseEntity.ok().contentType(selected).body(model);
  }

  /**
   * No validator: the stored state can differ from the one sent (RFC 9110, section 9.3.4).
   * Content-Location names the target, so the body is its current representation (section 8.7).
   */
  @PutMapping(
      path = "/listings/{id:" + PathPatterns.UUID + "}",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = {
        MediaTypes.HAL_FORMS_JSON_VALUE,
        MediaTypes.HAL_JSON_VALUE,
        MediaType.APPLICATION_JSON_VALUE
      })
  ResponseEntity<EntityModel<ListingView>> replace(
      @PathVariable UUID id,
      @RequestBody ListingInput input,
      @RequestHeader HttpHeaders requestHeaders,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request)
      throws HttpMediaTypeNotAcceptableException, MethodArgumentNotValidException {
    // Only the donor gets a 200, and the donor's representation holds the edit templates.
    boolean isDonor = true;
    MediaType selected =
        representations.selectBeside(request, isDonor, List.of(MediaType.TEXT_HTML));
    Listing listing = lookUp(() -> listings.findForEdit(id, user));
    Validators.requireMatch(requestHeaders, listing.version(), listing.updatedAt());
    inputValidation.requireValid(input, request);
    EntityModel<ListingView> model =
        assembler.toModel(listings.edit(listing, input.toChanges()), isDonor, user);
    ListingView view = model.getContent();
    return ResponseEntity.ok()
        .contentType(selected)
        .cacheControl(CacheControl.noStore())
        .header(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag())
        .header(
            HttpHeaders.LINK,
            RepresentationHeaders.alternate(view.self(), MediaType.TEXT_HTML_VALUE))
        .header(HttpHeaders.CONTENT_LOCATION, view.self())
        .body(model);
  }

  /** The patch applies to the input that the listing would send as a PUT (RFC 7396, section 1). */
  @PatchMapping(
      path = "/listings/{id:" + PathPatterns.UUID + "}",
      consumes = "application/merge-patch+json",
      produces = {
        MediaTypes.HAL_FORMS_JSON_VALUE,
        MediaTypes.HAL_JSON_VALUE,
        MediaType.APPLICATION_JSON_VALUE
      })
  ResponseEntity<EntityModel<ListingView>> patch(
      @PathVariable UUID id,
      @RequestBody JsonNode mergePatch,
      @RequestHeader HttpHeaders requestHeaders,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request)
      throws HttpMediaTypeNotAcceptableException, MethodArgumentNotValidException {
    // Only the donor gets a 200, and the donor's representation holds the edit templates.
    boolean isDonor = true;
    MediaType selected =
        representations.selectBeside(request, isDonor, List.of(MediaType.TEXT_HTML));
    // RFC 7396, section 2: a patch that is not an object replaces the whole target, here a listing.
    if (!mergePatch.isObject()) {
      throw new ErrorResponseException(HttpStatus.BAD_REQUEST);
    }
    Listing listing = lookUp(() -> listings.findForEdit(id, user));
    Validators.requireMatch(requestHeaders, listing.version(), listing.updatedAt());
    ListingInput input = patched(listing, mergePatch);
    inputValidation.requireValid(input, request);
    Listing saved = listings.edit(listing, input.toChanges());
    EntityModel<ListingView> model = assembler.toModel(saved, isDonor, user);
    ListingView view = model.getContent();
    return ResponseEntity.ok()
        .contentType(selected)
        .cacheControl(CacheControl.noStore())
        .eTag(validators.strong(saved.version(), view, selected, locale))
        .header(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag())
        .header(
            HttpHeaders.LINK,
            RepresentationHeaders.alternate(view.self(), MediaType.TEXT_HTML_VALUE))
        .header(HttpHeaders.CONTENT_LOCATION, view.self())
        .body(model);
  }

  private ListingInput patched(Listing listing, JsonNode mergePatch) {
    JsonNode patched = MergePatch.apply(mapper.valueToTree(ListingInput.of(listing)), mergePatch);
    try {
      return mapper.treeToValue(patched, ListingInput.class);
    } catch (JacksonException unreadable) {
      throw new ErrorResponseException(HttpStatus.BAD_REQUEST, unreadable);
    }
  }

  /** No entity tag: the target has no representation left (RFC 9110, section 8.8.3). */
  @DeleteMapping(path = "/listings/{id:" + PathPatterns.UUID + "}")
  ResponseEntity<Void> delete(
      @PathVariable UUID id,
      @RequestHeader HttpHeaders requestHeaders,
      @AuthenticationPrincipal CurrentUser user) {
    Listing listing = lookUp(() -> listings.findForTheDonor(id, user));
    Validators.requireMatch(requestHeaders, listing.version(), listing.updatedAt());
    listings.delete(listing);
    return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
  }

  /**
   * A favourite added or removed changes what an authenticated viewer sees but not the date of the
   * listing, so that viewer gets no Last-Modified: checkNotModified(String) checks no date and sets
   * no Last-Modified.
   */
  private static boolean isNotModified(
      NativeWebRequest request, String tag, Listing listing, CurrentUser user) {
    return user == null
        ? request.checkNotModified(tag, listing.updatedAt().toEpochMilli())
        : request.checkNotModified(tag);
  }

  private static boolean isDonor(CurrentUser user, Listing listing) {
    return user != null && user.id().equals(listing.donorId());
  }
}
