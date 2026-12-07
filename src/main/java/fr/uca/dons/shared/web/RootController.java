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

@Controller
class RootController {

  private static final List<MediaType> API_TYPES =
      List.of(MediaTypes.HAL_FORMS_JSON, MediaTypes.HAL_JSON, MediaType.APPLICATION_JSON);

  /** The root has no stored state, so its tags carry the version 0. */
  private static final long VERSION = 0;

  private final Representations representations;

  RootController(Representations representations) {
    this.representations = representations;
  }

  @GetMapping(path = "/", produces = MediaType.TEXT_HTML_VALUE)
  String page(
      Locale locale,
      NativeWebRequest request,
      HttpServletRequest servletRequest,
      HttpServletResponse response,
      Model model) {
    RootView view = view();
    describe(response, servletRequest, locale, view, MediaTypes.HAL_FORMS_JSON);
    if (request.checkNotModified(Validators.weak(VERSION, view, MediaType.TEXT_HTML, locale))) {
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
  ResponseEntity<RepresentationModel<?>> resource(
      Locale locale,
      NativeWebRequest request,
      HttpServletRequest servletRequest,
      HttpServletResponse response) {
    RootView view = view();
    MediaType selected =
        representations
            .select(request, API_TYPES)
            .orElseThrow(() -> new IllegalStateException("The mapping accepted no type."));
    describe(response, servletRequest, locale, view, MediaType.TEXT_HTML);
    if (request.checkNotModified(Validators.strong(VERSION, view, selected, locale))) {
      return null;
    }
    return ResponseEntity.ok()
        .contentType(selected)
        .body(new RepresentationModel<>(Link.of(view.self(), IanaLinkRelations.SELF)));
  }

  private static RootView view() {
    return new RootView(
        linkTo(methodOn(RootController.class).resource(null, null, null, null)).toUri().toString());
  }

  /** Sets the headers that a 200 and a 304 share. They must be set before the conditional check. */
  private static void describe(
      HttpServletResponse response,
      HttpServletRequest request,
      Locale locale,
      RootView view,
      MediaType otherRepresentation) {
    response.setHeader(
        HttpHeaders.CACHE_CONTROL,
        Credentials.arePresentIn(request) ? "private, no-cache" : "public, max-age=300");
    response.setHeader(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag());
    response.addHeader(
        HttpHeaders.LINK,
        Link.of(view.self(), IanaLinkRelations.ALTERNATE)
            .withType(otherRepresentation.toString())
            .toString());
  }
}
