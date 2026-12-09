package fr.uca.dons.identity.web;

import fr.uca.dons.identity.application.UserService;
import fr.uca.dons.identity.domain.User;
import fr.uca.dons.shared.web.PathPatterns;
import fr.uca.dons.shared.web.Validators;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Locale;
import java.util.UUID;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.context.request.NativeWebRequest;

@Controller
class UserHtmlController {

  private final UserService users;
  private final UserModelAssembler assembler;
  private final Validators validators;

  UserHtmlController(UserService users, UserModelAssembler assembler, Validators validators) {
    this.users = users;
    this.assembler = assembler;
    this.validators = validators;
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
    UserApiController.describe(response, servletRequest, locale, view, MediaTypes.HAL_FORMS_JSON);
    if (request.checkNotModified(
        validators.weak(user.version(), view, MediaType.TEXT_HTML, locale))) {
      return null;
    }
    model.addAttribute("page", view);
    return "identity/show";
  }
}
