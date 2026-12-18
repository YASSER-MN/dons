package fr.uca.dons.search.web;

import fr.uca.dons.search.application.SavedSearchService;
import fr.uca.dons.search.domain.SavedSearch;
import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.BelowSection;
import fr.uca.dons.shared.web.Credentials;
import fr.uca.dons.shared.web.InputValidation;
import fr.uca.dons.shared.web.MergePatch;
import fr.uca.dons.shared.web.PathPatterns;
import fr.uca.dons.shared.web.RepresentationHeaders;
import fr.uca.dons.shared.web.Representations;
import fr.uca.dons.shared.web.Section;
import fr.uca.dons.shared.web.Validators;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.servlet.ModelAndView;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Controller
@BelowSection(Section.SEARCHES)
@RequestMapping(
    "/users/{id:" + PathPatterns.UUID + "}/searches/{searchId:" + PathPatterns.UUID + "}")
class SearchController {

  private final SavedSearchService searches;
  private final SearchModelAssembler assembler;
  private final Representations representations;
  private final Validators validators;
  private final JsonMapper mapper;
  private final InputValidation inputValidation;

  SearchController(
      SavedSearchService searches,
      SearchModelAssembler assembler,
      Representations representations,
      Validators validators,
      JsonMapper mapper,
      InputValidation inputValidation) {
    this.searches = searches;
    this.assembler = assembler;
    this.representations = representations;
    this.validators = validators;
    this.mapper = mapper;
    this.inputValidation = inputValidation;
  }

  @GetMapping(produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView page(
      @PathVariable UUID id,
      @PathVariable UUID searchId,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request,
      HttpServletResponse response) {
    SavedSearch search = SearchRefusals.lookUp(() -> searches.find(user, id, searchId));
    String self = SearchLinkBuilder.searchOf(id, searchId);
    SearchPageView view =
        new SearchPageView(
            assembler.toPageItem(search),
            search.notifies(),
            SearchLinkBuilder.editFormOf(id, searchId),
            SearchLinkBuilder.searchesOf(id, null));
    RepresentationHeaders.describe(
        response, locale, Credentials.PRIVATE_POLICY, self, MediaTypes.HAL_FORMS_JSON_VALUE);
    if (request.checkNotModified(validators.page(search.version(), view, locale, user))) {
      return null;
    }
    return new ModelAndView("search/search", Map.of("page", view));
  }

  @GetMapping(
      produces = {
        MediaTypes.HAL_FORMS_JSON_VALUE,
        MediaTypes.HAL_JSON_VALUE,
        MediaType.APPLICATION_JSON_VALUE
      })
  ResponseEntity<EntityModel<SearchView>> show(
      @PathVariable UUID id,
      @PathVariable UUID searchId,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request,
      HttpServletResponse response)
      throws HttpMediaTypeNotAcceptableException {
    // Only the owner reads a saved search, and the owner may change it.
    MediaType selected = representations.selectBeside(request, true, List.of(MediaType.TEXT_HTML));
    SavedSearch search = SearchRefusals.lookUp(() -> searches.find(user, id, searchId));
    EntityModel<SearchView> model = assembler.toModel(search);
    SearchView view = model.getContent();
    RepresentationHeaders.describe(
        response, locale, Credentials.PRIVATE_POLICY, view.self(), MediaType.TEXT_HTML_VALUE);
    if (request.checkNotModified(validators.strong(search.version(), view, selected, locale))) {
      return null;
    }
    return ResponseEntity.ok().contentType(selected).body(model);
  }

  @PatchMapping(
      consumes = MergePatch.MEDIA_TYPE,
      produces = {
        MediaTypes.HAL_FORMS_JSON_VALUE,
        MediaTypes.HAL_JSON_VALUE,
        MediaType.APPLICATION_JSON_VALUE
      })
  ResponseEntity<EntityModel<SearchView>> patch(
      @PathVariable UUID id,
      @PathVariable UUID searchId,
      @RequestBody JsonNode mergePatch,
      @RequestHeader HttpHeaders requestHeaders,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request)
      throws HttpMediaTypeNotAcceptableException, MethodArgumentNotValidException {
    MediaType selected = representations.selectBeside(request, true, List.of(MediaType.TEXT_HTML));
    MergePatch.requireObject(mergePatch);
    SavedSearch search = SearchRefusals.lookUp(() -> searches.find(user, id, searchId));
    Validators.requireTagMatch(requestHeaders, search.version());
    SearchInput input =
        MergePatch.patched(mapper, SearchInput.of(search), mergePatch, SearchInput.class);
    BindingResult binding = inputValidation.validate(input);
    input.rejectChangedFilters(search, binding);
    inputValidation.requireNoErrors(binding, request);
    SavedSearch saved = searches.changeNotify(search, input.notifies());
    EntityModel<SearchView> model = assembler.toModel(saved);
    SearchView view = model.getContent();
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

  /** No entity tag: the target has no representation left (RFC 9110, section 8.8.3). */
  @DeleteMapping
  ResponseEntity<Void> delete(
      @PathVariable UUID id,
      @PathVariable UUID searchId,
      @RequestHeader HttpHeaders requestHeaders,
      @AuthenticationPrincipal CurrentUser user) {
    SavedSearch search = SearchRefusals.lookUp(() -> searches.find(user, id, searchId));
    Validators.requireTagMatch(requestHeaders, search.version());
    searches.delete(search);
    return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
  }
}
