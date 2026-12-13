package fr.uca.dons.identity.web;

import fr.uca.dons.identity.application.Registration;
import fr.uca.dons.identity.application.UserService;
import fr.uca.dons.identity.domain.User;
import fr.uca.dons.identity.domain.UsernameTakenException;
import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.Credentials;
import fr.uca.dons.shared.web.PathPatterns;
import fr.uca.dons.shared.web.Representations;
import fr.uca.dons.shared.web.Validators;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.Locale;
import java.util.UUID;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.context.request.NativeWebRequest;

@Controller
class UserController {

  private final UserService users;
  private final UserModelAssembler assembler;
  private final Representations representations;
  private final Validators validators;

  UserController(
      UserService users,
      UserModelAssembler assembler,
      Representations representations,
      Validators validators) {
    this.users = users;
    this.assembler = assembler;
    this.representations = representations;
    this.validators = validators;
  }

  @PostMapping(
      path = "/users",
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
  ResponseEntity<EntityModel<UserView>> register(
      @Valid @RequestBody RegistrationInput input, Locale locale, NativeWebRequest request) {
    User user;
    try {
      user =
          users.register(new Registration(input.username(), input.displayName(), input.password()));
    } catch (UsernameTakenException taken) {
      throw new ErrorResponseException(HttpStatus.CONFLICT);
    }
    EntityModel<UserView> model = assembler.toModel(user);
    return ResponseEntity.created(model.getRequiredLink(IanaLinkRelations.SELF).toUri())
        .cacheControl(CacheControl.noStore())
        .header(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag())
        .contentType(selected(request))
        .body(model);
  }

  @GetMapping(path = "/users/{id:" + PathPatterns.UUID + "}", produces = MediaType.TEXT_HTML_VALUE)
  String page(
      @PathVariable UUID id,
      Locale locale,
      NativeWebRequest request,
      HttpServletRequest servletRequest,
      HttpServletResponse response,
      Model model) {
    User user = users.find(id).orElseThrow(() -> new ErrorResponseException(HttpStatus.NOT_FOUND));
    UserView view = assembler.toView(user);
    describe(response, servletRequest, locale, view, MediaTypes.HAL_JSON);
    if (request.checkNotModified(
        validators.weak(user.version(), view, MediaType.TEXT_HTML, locale))) {
      return null;
    }
    model.addAttribute("page", view);
    return "identity/show";
  }

  @GetMapping(
      path = "/users/{id:" + PathPatterns.UUID + "}",
      produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
  ResponseEntity<EntityModel<UserView>> show(
      @PathVariable UUID id,
      @AuthenticationPrincipal CurrentUser viewer,
      Locale locale,
      NativeWebRequest request,
      HttpServletRequest servletRequest,
      HttpServletResponse response) {
    User user = users.find(id).orElseThrow(() -> new ErrorResponseException(HttpStatus.NOT_FOUND));
    EntityModel<UserView> model = assembler.toModel(user, viewer);
    UserView view = model.getContent();
    MediaType selected = selected(request);
    describe(response, servletRequest, locale, view, MediaType.TEXT_HTML);
    if (request.checkNotModified(validators.strong(user.version(), view, selected, locale))) {
      return null;
    }
    return ResponseEntity.ok().contentType(selected).body(model);
  }

  // A 304 carries the headers of the 200 (RFC 9110, section 15.4.5): they are set before the check.
  private static void describe(
      HttpServletResponse response,
      HttpServletRequest request,
      Locale locale,
      UserView view,
      MediaType otherRepresentation) {
    response.setHeader(
        HttpHeaders.CACHE_CONTROL, Credentials.cachePolicy(request, "public, max-age=300"));
    response.setHeader(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag());
    response.addHeader(
        HttpHeaders.LINK,
        Link.of(view.self(), IanaLinkRelations.ALTERNATE)
            .withType(otherRepresentation.toString())
            .toString());
  }

  // A user representation holds no template, so it has no HAL-FORMS form.
  private MediaType selected(NativeWebRequest request) {
    return representations
        .select(request, false)
        .orElseThrow(() -> new IllegalStateException("The mapping accepted no type."));
  }
}
