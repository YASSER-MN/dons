package fr.uca.dons.listing.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import fr.uca.dons.listing.application.ListingService;
import fr.uca.dons.listing.domain.Listing;
import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.BelowSection;
import fr.uca.dons.shared.web.Section;
import fr.uca.dons.shared.web.SeeOther;
import jakarta.servlet.http.HttpServletResponse;
import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.ModelAndView;

@Controller
@BelowSection(Section.LISTINGS)
class ListingCreateFormController {

  private static final PublicationFormInput EMPTY =
      new PublicationFormInput(null, null, null, null, null, null);

  private final ListingService listings;
  private final ListingModelAssembler assembler;
  private final FormErrors formErrors;

  ListingCreateFormController(
      ListingService listings, ListingModelAssembler assembler, FormErrors formErrors) {
    this.listings = listings;
    this.assembler = assembler;
    this.formErrors = formErrors;
  }

  static URI url() {
    return linkTo(methodOn(ListingCreateFormController.class).form(null, null)).toUri();
  }

  /** A ModelAndView: the link builder cannot record a call of a method that returns a String. */
  @GetMapping(path = "/listings/form", produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView form(Locale locale, HttpServletResponse response) {
    return page(HttpStatus.OK, EMPTY, List.of(), locale, response);
  }

  @PostMapping(
      path = "/listings/form",
      consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
      produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView submit(
      PublicationFormInput input,
      @AuthenticationPrincipal CurrentUser donor,
      Locale locale,
      HttpServletResponse response) {
    List<String> errors = formErrors.of(input, input::toInput, locale);
    if (!errors.isEmpty()) {
      return page(HttpStatus.UNPROCESSABLE_CONTENT, input, errors, locale, response);
    }
    Listing published = listings.publish(donor, input.toInput().toPublication());
    SeeOther.write(assembler.pageOf(published.id()), response);
    // No view: the redirect has no body.
    return null;
  }

  private ModelAndView page(
      HttpStatus status,
      PublicationFormInput values,
      List<String> errors,
      Locale locale,
      HttpServletResponse response) {
    response.setStatus(status.value());
    // The page holds a CSRF token of one visitor: no cache may keep it.
    response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    response.setHeader(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag());
    return new ModelAndView(
        "listing/create", Map.of("page", assembler.toCreateForm(values, errors)));
  }
}
