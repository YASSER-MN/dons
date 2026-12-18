package fr.uca.dons.search.web;

import fr.uca.dons.listing.application.SearchCriteria;
import fr.uca.dons.listing.web.FormErrors;
import fr.uca.dons.listing.web.SearchParameters;
import fr.uca.dons.search.application.SavedSearchService;
import fr.uca.dons.search.domain.SavedSearch;
import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.BelowSection;
import fr.uca.dons.shared.web.PathPatterns;
import fr.uca.dons.shared.web.Section;
import fr.uca.dons.shared.web.SeeOther;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

@Controller
@BelowSection(Section.SEARCHES)
@RequestMapping("/users/{id:" + PathPatterns.UUID + "}/searches/form")
class SearchCreateFormController {

  private final SavedSearchService searches;
  private final SearchModelAssembler assembler;
  private final FormErrors formErrors;

  SearchCreateFormController(
      SavedSearchService searches, SearchModelAssembler assembler, FormErrors formErrors) {
    this.searches = searches;
    this.assembler = assembler;
    this.formErrors = formErrors;
  }

  /** The query of a listing search fills the fields, so a search is saved as it was run. */
  @GetMapping(produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView form(
      @PathVariable UUID id,
      @RequestParam MultiValueMap<String, String> query,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      HttpServletResponse response) {
    SearchRefusals.lookUp(() -> searches.requireOwner(user, id));
    SearchCriteria criteria = SearchParameters.ofFilters(query);
    SearchFormInput values =
        new SearchFormInput(
            criteria.text(),
            criteria.zone() == null ? null : criteria.zone().code(),
            criteria.condition() == null ? null : criteria.condition().code(),
            criteria.delivery() == null ? null : criteria.delivery().code(),
            String.join(" ", criteria.keywords()),
            true);
    return page(HttpStatus.OK, id, values, List.of(), locale, response);
  }

  @PostMapping(
      consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
      produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView submit(
      @PathVariable UUID id,
      SearchFormInput input,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      HttpServletResponse response) {
    // Another user gets 404 before any field is judged, so a 422 never shows the path is open.
    SearchRefusals.lookUp(() -> searches.requireOwner(user, id));
    List<String> errors = formErrors.of(input, input::toInput, locale);
    if (!errors.isEmpty()) {
      return page(HttpStatus.UNPROCESSABLE_CONTENT, id, input, errors, locale, response);
    }
    SearchInput search = input.toInput();
    SavedSearch saved = searches.save(user, id, search.toFilters(), search.notifies());
    SeeOther.write(SearchLinkBuilder.searchOf(id, saved.id()), response);
    // No view: the redirect has no body.
    return null;
  }

  private ModelAndView page(
      HttpStatus status,
      UUID id,
      SearchFormInput values,
      List<String> errors,
      Locale locale,
      HttpServletResponse response) {
    response.setStatus(status.value());
    // The page holds a CSRF token of one visitor: no cache may keep it.
    response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    response.setHeader(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag());
    return new ModelAndView(
        "search/create-form", Map.of("page", assembler.toCreateForm(id, values, errors)));
  }
}
