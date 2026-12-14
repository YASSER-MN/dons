package fr.uca.dons.search.web;

import static fr.uca.dons.shared.PageDirection.AFTER;
import static fr.uca.dons.shared.PageDirection.BEFORE;

import fr.uca.dons.search.application.SavedSearchService;
import fr.uca.dons.search.application.SearchCursor;
import fr.uca.dons.search.application.SearchPage;
import fr.uca.dons.search.domain.SavedSearch;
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
import org.springframework.hateoas.mediatype.Affordances;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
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
@RequestMapping("/users/{id:" + PathPatterns.UUID + "}/searches")
class SearchesController {

  private final SavedSearchService searches;
  private final SearchModelAssembler assembler;
  private final Representations representations;
  private final Validators validators;
  private final InputValidation inputValidation;

  SearchesController(
      SavedSearchService searches,
      SearchModelAssembler assembler,
      Representations representations,
      Validators validators,
      InputValidation inputValidation) {
    this.searches = searches;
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
    SearchCursor cursor = SearchCursorToken.read(after, before);
    SearchPage page =
        SearchRefusals.lookUp(() -> searches.list(user, id, cursor, Pagination.PAGE_SIZE));
    String self = SearchLinkBuilder.searchesOf(id, cursor);
    SearchesPageView view =
        new SearchesPageView(
            self,
            SearchLinkBuilder.createFormOf(id),
            pagination(id, page),
            page.searches().stream().map(assembler::toPageItem).toList());
    RepresentationHeaders.describe(
        response, locale, Credentials.PRIVATE_POLICY, self, MediaTypes.HAL_FORMS_JSON_VALUE);
    if (request.checkNotModified(validators.weak(0, view, MediaType.TEXT_HTML, locale))) {
      return null;
    }
    return new ModelAndView("search/searches", Map.of("page", view));
  }

  /** A collection carries no version of its own: its tag holds 0. Only the owner reads it. */
  @GetMapping(
      produces = {
        MediaTypes.HAL_FORMS_JSON_VALUE,
        MediaTypes.HAL_JSON_VALUE,
        MediaType.APPLICATION_JSON_VALUE
      })
  ResponseEntity<CollectionModel<EntityModel<SearchView>>> list(
      @PathVariable UUID id,
      @RequestParam(required = false) String after,
      @RequestParam(required = false) String before,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request,
      HttpServletResponse response)
      throws HttpMediaTypeNotAcceptableException {
    MediaType selected = representations.selectBeside(request, true, List.of(MediaType.TEXT_HTML));
    SearchCursor cursor = SearchCursorToken.read(after, before);
    SearchPage page =
        SearchRefusals.lookUp(() -> searches.list(user, id, cursor, Pagination.PAGE_SIZE));
    List<EntityModel<SearchView>> items = page.searches().stream().map(assembler::toModel).toList();
    String self = SearchLinkBuilder.searchesOf(id, cursor);
    SearchesView view =
        new SearchesView(
            self, pagination(id, page), items.stream().map(EntityModel::getContent).toList());
    RepresentationHeaders.describe(
        response, locale, Credentials.PRIVATE_POLICY, self, MediaType.TEXT_HTML_VALUE);
    if (request.checkNotModified(validators.strong(0, view, selected, locale))) {
      return null;
    }
    List<Link> links = new ArrayList<>(List.of(withTheCreateTemplate(Link.of(self), id)));
    links.addAll(view.pagination().links());
    return ResponseEntity.ok().contentType(selected).body(CollectionModel.of(items, links));
  }

  @PostMapping(
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
  ResponseEntity<EntityModel<SearchView>> save(
      @PathVariable UUID id,
      @RequestBody SearchInput input,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request)
      throws HttpMediaTypeNotAcceptableException, MethodArgumentNotValidException {
    MediaType selected = representations.selectBeside(request, false, List.of(MediaType.TEXT_HTML));
    inputValidation.requireValid(input, request);
    SavedSearch search =
        SearchRefusals.lookUp(() -> searches.save(user, id, input.toFilters(), input.notifies()));
    EntityModel<SearchView> model = assembler.toModel(search);
    SearchView view = model.getContent();
    return Created.of(
            URI.create(view.self()),
            selected,
            validators.strong(search.version(), view, selected, locale),
            locale)
        .body(model);
  }

  /** A later page has its cursor in its own URL, so the template names the first page. */
  private static Link withTheCreateTemplate(Link self, UUID id) {
    return Affordances.of(self)
        .afford(HttpMethod.POST)
        .withInput(InputRecordMetadata.of(SearchInput.class))
        .withInputMediaType(MediaType.APPLICATION_JSON)
        .withTarget(Link.of(SearchLinkBuilder.searchesOf(id, null)))
        .toLink();
  }

  private static Pagination pagination(UUID id, SearchPage page) {
    List<String> prev =
        page.hasPrevious()
            ? List.of(SearchLinkBuilder.searchesOf(id, edge(page.searches().getFirst(), BEFORE)))
            : List.of();
    List<String> next =
        page.hasNext()
            ? List.of(SearchLinkBuilder.searchesOf(id, edge(page.searches().getLast(), AFTER)))
            : List.of();
    return Pagination.of(prev, next);
  }

  /** The values come from the database, so the next query compares with the stored instant. */
  private static SearchCursor edge(SavedSearch search, PageDirection direction) {
    return new SearchCursor(search.createdAt(), search.id(), direction);
  }
}
