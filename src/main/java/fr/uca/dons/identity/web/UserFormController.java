package fr.uca.dons.identity.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import fr.uca.dons.identity.application.Registration;
import fr.uca.dons.identity.application.UserService;
import fr.uca.dons.identity.domain.User;
import fr.uca.dons.identity.domain.UsernameTakenException;
import fr.uca.dons.shared.web.BrokenRules;
import fr.uca.dons.shared.web.BrokenRules.BrokenRule;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.springframework.context.MessageSource;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.ModelAndView;

@Controller
class UserFormController {

  private final UserService users;
  private final UserModelAssembler assembler;
  private final MessageSource messages;
  private final BrokenRules brokenRules;

  UserFormController(
      UserService users,
      UserModelAssembler assembler,
      MessageSource messages,
      BrokenRules brokenRules) {
    this.users = users;
    this.assembler = assembler;
    this.messages = messages;
    this.brokenRules = brokenRules;
  }

  // Not a view name: the link builder records a call on a proxy of the return type, and String is
  // final.
  @GetMapping(path = "/users/form", produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView form(Locale locale, HttpServletResponse response) {
    return page(HttpStatus.OK, "", "", List.of(), locale, response);
  }

  @PostMapping(
      path = "/users/form",
      consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE,
      produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView register(
      @Valid RegistrationInput input,
      BindingResult binding,
      Locale locale,
      HttpServletResponse response) {
    if (binding.hasErrors()) {
      List<String> broken =
          brokenRules.of(binding, locale).stream().map(BrokenRule::message).toList();
      return page(HttpStatus.UNPROCESSABLE_CONTENT, input, broken, locale, response);
    }
    User user;
    try {
      user =
          users.register(new Registration(input.username(), input.displayName(), input.password()));
    } catch (UsernameTakenException taken) {
      String message = messages.getMessage("registration.usernameTaken", null, locale);
      return page(HttpStatus.CONFLICT, input, List.of(message), locale, response);
    }
    response.setStatus(HttpStatus.SEE_OTHER.value());
    response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    response.setHeader(
        HttpHeaders.LOCATION,
        assembler.toModel(user).getRequiredLink(IanaLinkRelations.SELF).getHref());
    // No view: the redirect has no body.
    return null;
  }

  private ModelAndView page(
      HttpStatus status,
      RegistrationInput input,
      List<String> errors,
      Locale locale,
      HttpServletResponse response) {
    return page(
        status,
        Objects.requireNonNullElse(input.username(), ""),
        Objects.requireNonNullElse(input.displayName(), ""),
        errors,
        locale,
        response);
  }

  // The password is never a value of the page (S-01).
  private ModelAndView page(
      HttpStatus status,
      String username,
      String displayName,
      List<String> errors,
      Locale locale,
      HttpServletResponse response) {
    // The page holds a CSRF token of one visitor: no cache may keep it.
    response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    response.setHeader(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag());
    String action = linkTo(methodOn(UserFormController.class).form(null, null)).toUri().toString();
    ModelAndView page =
        new ModelAndView(
            "identity/register",
            "page",
            new RegistrationFormView(action, username, displayName, !errors.isEmpty(), errors));
    page.setStatus(status);
    return page;
  }
}
