package fr.uca.dons.listing.web;

import static fr.uca.dons.listing.web.ListingRefusals.lookUp;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import fr.uca.dons.listing.application.ListingService;
import fr.uca.dons.listing.domain.Listing;
import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.BrokenRules;
import fr.uca.dons.shared.web.BrokenRules.BrokenRule;
import fr.uca.dons.shared.web.InputValidation;
import fr.uca.dons.shared.web.PathPatterns;
import fr.uca.dons.shared.web.RootController;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;

@Controller
class ListingFormController {

  private static final String DELETE_ACTION = "delete";

  private final ListingService listings;
  private final ListingModelAssembler assembler;
  private final InputValidation validation;
  private final BrokenRules brokenRules;
  private final MessageSource messages;

  ListingFormController(
      ListingService listings,
      ListingModelAssembler assembler,
      InputValidation validation,
      BrokenRules brokenRules,
      MessageSource messages) {
    this.listings = listings;
    this.assembler = assembler;
    this.validation = validation;
    this.brokenRules = brokenRules;
    this.messages = messages;
  }

  /** A ModelAndView: the link builder cannot record a call of a method that returns a String. */
  @GetMapping(
      path = "/listings/{id:" + PathPatterns.UUID + "}/form",
      produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView form(
      @PathVariable UUID id,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      HttpServletResponse response) {
    Listing listing = lookUp(() -> listings.findForTheDonor(id, user));
    // The page holds a CSRF token of one visitor: no cache may keep it.
    response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    response.setHeader(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag());
    return new ModelAndView("listing/edit", Map.of("page", assembler.toForm(listing)));
  }

  @PostMapping(
      path = "/listings/{id:" + PathPatterns.UUID + "}/form",
      consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
      produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView submit(
      @PathVariable UUID id,
      ListingFormInput input,
      // Read by Spring MVC: with it a value that does not convert binds null; without it, 422.
      BindingResult conversion,
      @RequestParam(name = "action", required = false) String action,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      HttpServletResponse response) {
    // The version names the state that the form showed: without it the request is malformed.
    if (input.version() == null) {
      throw new ErrorResponseException(HttpStatus.BAD_REQUEST);
    }
    // The edit form posts no action and the delete form posts the only action that exists.
    if (action != null && !DELETE_ACTION.equals(action)) {
      throw new ErrorResponseException(HttpStatus.BAD_REQUEST);
    }
    Listing listing = lookUp(() -> listings.findForTheDonor(id, user));
    try {
      return answer(listing, input, action, locale, response);
    } catch (OptimisticLockingFailureException changedSinceTheRead) {
      // Another write committed between the read and the save: the state read again has a newer
      // version, so the form answers its own conflict.
      return answer(
          lookUp(() -> listings.findForTheDonor(id, user)), input, action, locale, response);
    }
  }

  private ModelAndView answer(
      Listing listing,
      ListingFormInput input,
      String action,
      Locale locale,
      HttpServletResponse response) {
    if (DELETE_ACTION.equals(action)) {
      return delete(listing, input.version(), locale, response);
    }
    return edit(listing, input, locale, response);
  }

  /** A given listing can still be deleted (F-13). */
  private ModelAndView delete(
      Listing listing, Long version, Locale locale, HttpServletResponse response) {
    if (!listing.version().equals(version)) {
      String conflict = messages.getMessage("listing.delete.conflict", null, locale);
      return page(
          HttpStatus.CONFLICT,
          listing,
          ListingFormInput.of(listing),
          List.of(conflict),
          locale,
          response);
    }
    listings.delete(listing);
    return seeOther(
        linkTo(methodOn(RootController.class).resource(null, null, null, null)).toUri().toString(),
        response);
  }

  private ModelAndView edit(
      Listing listing, ListingFormInput input, Locale locale, HttpServletResponse response) {
    // A given listing keeps its form page, which then holds only the delete form (F-13).
    if (listing.given()) {
      String refusal = messages.getMessage("listing.edit.given", null, locale);
      return page(HttpStatus.CONFLICT, listing, input, List.of(refusal), locale, response);
    }
    if (!listing.version().equals(input.version())) {
      String conflict = messages.getMessage("listing.edit.conflict", null, locale);
      return page(HttpStatus.CONFLICT, listing, input, List.of(conflict), locale, response);
    }
    List<String> errors = errorsOf(input, locale);
    if (!errors.isEmpty()) {
      return page(HttpStatus.UNPROCESSABLE_CONTENT, listing, input, errors, locale, response);
    }
    listings.edit(listing, input.toInput().toChanges());
    return seeOther(assembler.pageOf(listing.id()), response);
  }

  /** The keyword text is checked first, because toInput splits it. */
  private List<String> errorsOf(ListingFormInput input, Locale locale) {
    BindingResult binding = validation.validate(input);
    if (!binding.hasErrors()) {
      binding = validation.validate(input.toInput());
    }
    return brokenRules.of(binding, locale).stream().map(BrokenRule::message).toList();
  }

  /** No view: the redirect has no body. */
  private static ModelAndView seeOther(String location, HttpServletResponse response) {
    response.setStatus(HttpStatus.SEE_OTHER.value());
    response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    response.setHeader(HttpHeaders.LOCATION, location);
    return null;
  }

  /** The form page again, with these values in the edit form, the current version and messages. */
  private ModelAndView page(
      HttpStatus status,
      Listing listing,
      ListingFormInput input,
      List<String> errors,
      Locale locale,
      HttpServletResponse response) {
    response.setStatus(status.value());
    response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    response.setHeader(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag());
    return new ModelAndView(
        "listing/edit", Map.of("page", assembler.toForm(listing, input, errors)));
  }
}
