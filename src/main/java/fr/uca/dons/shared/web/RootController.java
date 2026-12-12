package fr.uca.dons.shared.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Locale;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.RepresentationModel;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.context.request.NativeWebRequest;

/** The entry resource. Other features link to it through the public handler. */
@Controller
public class RootController {

  /** The root has no stored state, so its tags carry the version 0. */
  private static final long VERSION = 0;

  private final Representations representations;
  private final Validators validators;
  private final AccountLinks accounts;
  private final ListingLinks listings;

  RootController(
      Representations representations,
      Validators validators,
      AccountLinks accounts,
      ListingLinks listings) {
    this.representations = representations;
    this.validators = validators;
    this.accounts = accounts;
    this.listings = listings;
  }

  @GetMapping(path = "/", produces = MediaType.TEXT_HTML_VALUE)
  String page(
      Locale locale,
      NativeWebRequest request,
      HttpServletRequest servletRequest,
      HttpServletResponse response,
      Model model) {
    RootView view = view(currentUser(servletRequest));
    describe(response, servletRequest, locale, view, MediaTypes.HAL_FORMS_JSON);
    if (request.checkNotModified(validators.weak(VERSION, view, MediaType.TEXT_HTML, locale))) {
      return null;
    }
    model.addAttribute("page", view);
    return "root/show";
  }

  @GetMapping(
      path = "/",
      produces = {
        MediaTypes.HAL_FORMS_JSON_VALUE,
        MediaTypes.HAL_JSON_VALUE,
        MediaType.APPLICATION_JSON_VALUE
      })
  public ResponseEntity<RepresentationModel<?>> resource(
      Locale locale,
      NativeWebRequest request,
      HttpServletRequest servletRequest,
      HttpServletResponse response) {
    Link me = currentUser(servletRequest);
    RootView view = view(me);
    // The registration template exists for every user, so HAL-FORMS always exists here.
    MediaType selected =
        representations
            .select(request, true)
            .orElseThrow(() -> new IllegalStateException("The mapping accepted no type."));
    describe(response, servletRequest, locale, view, MediaType.TEXT_HTML);
    if (request.checkNotModified(validators.strong(VERSION, view, selected, locale))) {
      return null;
    }
    RepresentationModel<?> model =
        new RepresentationModel<>(
            accounts.withRegistration(Link.of(view.self(), IanaLinkRelations.SELF)));
    model.add(listings.toTheListings());
    model.add(listings.toTheSearch());
    model.add(listings.toTheVocabularies());
    if (me != null) {
      model.add(me);
    }
    return ResponseEntity.ok().contentType(selected).body(model);
  }

  /** A link appears only when the user can follow it: an anonymous request gets none. */
  private Link currentUser(HttpServletRequest request) {
    return request.getUserPrincipal() == null ? null : accounts.toTheCurrentUser();
  }

  private RootView view(Link me) {
    String self =
        linkTo(methodOn(RootController.class).resource(null, null, null, null)).toUri().toString();
    String collection = listings.toTheListings().getHref();
    List<RootView.Vocabulary> vocabularies =
        listings.toTheVocabularies().stream()
            .map(link -> new RootView.Vocabulary(link.getRel().value(), link.getHref()))
            .toList();
    if (me == null) {
      return new RootView(
          self,
          collection,
          vocabularies,
          null,
          accounts.ofTheLoginPage().toString(),
          accounts.ofTheRegistrationForm().toString(),
          null,
          true,
          false);
    }
    return new RootView(
        self,
        collection,
        vocabularies,
        me.getHref(),
        null,
        null,
        accounts.ofTheLogoutAction().toString(),
        false,
        true);
  }

  /** Sets the headers that a 200 and a 304 share. They must be set before the conditional check. */
  private static void describe(
      HttpServletResponse response,
      HttpServletRequest request,
      Locale locale,
      RootView view,
      MediaType otherRepresentation) {
    // The page of an authenticated user holds a CSRF token: no cache may keep it.
    response.setHeader(
        HttpHeaders.CACHE_CONTROL,
        Credentials.arePresentIn(request) ? "private, no-store" : "public, max-age=300");
    response.setHeader(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag());
    response.addHeader(
        HttpHeaders.LINK,
        Link.of(view.self(), IanaLinkRelations.ALTERNATE)
            .withType(otherRepresentation.toString())
            .toString());
  }
}
