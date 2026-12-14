package fr.uca.dons.search.web;

import fr.uca.dons.search.application.SavedSearchService;
import fr.uca.dons.search.domain.SavedSearch;
import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.Credentials;
import fr.uca.dons.shared.web.PathPatterns;
import fr.uca.dons.shared.web.RepresentationHeaders;
import fr.uca.dons.shared.web.Representations;
import fr.uca.dons.shared.web.Validators;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.servlet.ModelAndView;

@Controller
@RequestMapping(
    "/users/{id:" + PathPatterns.UUID + "}/searches/{searchId:" + PathPatterns.UUID + "}")
class SearchController {

  private final SavedSearchService searches;
  private final SearchModelAssembler assembler;
  private final Representations representations;
  private final Validators validators;

  SearchController(
      SavedSearchService searches,
      SearchModelAssembler assembler,
      Representations representations,
      Validators validators) {
    this.searches = searches;
    this.assembler = assembler;
    this.representations = representations;
    this.validators = validators;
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
    SearchPageView view = new SearchPageView(self, assembler.toPageItem(search), search.notifies());
    RepresentationHeaders.describe(
        response, locale, Credentials.PRIVATE_POLICY, self, MediaTypes.HAL_JSON_VALUE);
    if (request.checkNotModified(
        validators.weak(search.version(), view, MediaType.TEXT_HTML, locale))) {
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
    MediaType selected = representations.selectBeside(request, false, List.of(MediaType.TEXT_HTML));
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
}
