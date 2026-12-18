package fr.uca.dons.search.web;

import fr.uca.dons.search.application.SavedSearchService;
import fr.uca.dons.search.domain.SavedSearch;
import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.BelowSection;
import fr.uca.dons.shared.web.FormActions;
import fr.uca.dons.shared.web.InputValidation;
import fr.uca.dons.shared.web.PathPatterns;
import fr.uca.dons.shared.web.Section;
import fr.uca.dons.shared.web.SeeOther;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.context.MessageSource;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.ModelAndView;

@Controller
@BelowSection(Section.SEARCHES)
@RequestMapping(
    "/users/{id:" + PathPatterns.UUID + "}/searches/{searchId:" + PathPatterns.UUID + "}/form")
class SearchEditFormController {

  private final SavedSearchService searches;
  private final SearchModelAssembler assembler;
  private final MessageSource messages;
  private final InputValidation validation;

  SearchEditFormController(
      SavedSearchService searches,
      SearchModelAssembler assembler,
      MessageSource messages,
      InputValidation validation) {
    this.searches = searches;
    this.assembler = assembler;
    this.messages = messages;
    this.validation = validation;
  }

  /** A ModelAndView: the link builder cannot record a call of a method that returns a String. */
  @GetMapping(produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView form(
      @PathVariable UUID id,
      @PathVariable UUID searchId,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      HttpServletResponse response) {
    SavedSearch search = SearchRefusals.lookUp(() -> searches.find(user, id, searchId));
    // The page holds a CSRF token of one visitor: no cache may keep it.
    response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    response.setHeader(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag());
    return new ModelAndView(
        "search/edit-form",
        Map.of("page", assembler.toEditForm(search, search.notifies(), List.of())));
  }

  @PostMapping(
      consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
      produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView submit(
      @PathVariable UUID id,
      @PathVariable UUID searchId,
      SearchEditFormInput input,
      // With it a value that does not convert binds null and records an error; without it, 422.
      BindingResult conversion,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      HttpServletResponse response) {
    // Another user gets 404 before any field is judged, so a 400 never shows the path is open.
    SavedSearch search = SearchRefusals.lookUp(() -> searches.find(user, id, searchId));
    // The search-edit-form row lists 400 for a refused field value, not 422.
    if (conversion.hasErrors() || validation.validate(input).hasErrors()) {
      throw new ErrorResponseException(HttpStatus.BAD_REQUEST);
    }
    // The version names the state that the form showed: without it the request is malformed.
    if (input.version() == null) {
      throw new ErrorResponseException(HttpStatus.BAD_REQUEST);
    }
    FormActions.requireKnown(input.action());
    try {
      return answer(search, input, locale, response);
    } catch (OptimisticLockingFailureException changedSinceTheRead) {
      // Another write committed between the read and the save: the state read again has a newer
      // version, so the form answers its own conflict.
      return answer(
          SearchRefusals.lookUp(() -> searches.find(user, id, searchId)), input, locale, response);
    }
  }

  private ModelAndView answer(
      SavedSearch search, SearchEditFormInput input, Locale locale, HttpServletResponse response) {
    if (FormActions.DELETE.equals(input.action())) {
      return delete(search, input.version(), locale, response);
    }
    return edit(search, input, locale, response);
  }

  /** The page after a stale delete shows the box as stored: the request sent no box. */
  private ModelAndView delete(
      SavedSearch search, Long version, Locale locale, HttpServletResponse response) {
    if (!search.version().equals(version)) {
      String conflict = messages.getMessage("search.delete.conflict", null, locale);
      return page(HttpStatus.CONFLICT, search, search.notifies(), conflict, locale, response);
    }
    searches.delete(search);
    SeeOther.write(SearchLinkBuilder.searchesOf(search.ownerId(), null), response);
    // No view: the redirect has no body.
    return null;
  }

  private ModelAndView edit(
      SavedSearch search, SearchEditFormInput input, Locale locale, HttpServletResponse response) {
    if (!search.version().equals(input.version())) {
      String conflict = messages.getMessage("search.edit.conflict", null, locale);
      return page(HttpStatus.CONFLICT, search, input.notifiesOn(), conflict, locale, response);
    }
    searches.changeNotify(search, input.notifiesOn());
    SeeOther.write(SearchLinkBuilder.searchOf(search.ownerId(), search.id()), response);
    return null;
  }

  /** The form page again, with this box state, the current version and the message. */
  private ModelAndView page(
      HttpStatus status,
      SavedSearch search,
      boolean notifies,
      String error,
      Locale locale,
      HttpServletResponse response) {
    response.setStatus(status.value());
    response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    response.setHeader(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag());
    return new ModelAndView(
        "search/edit-form", Map.of("page", assembler.toEditForm(search, notifies, List.of(error))));
  }
}
