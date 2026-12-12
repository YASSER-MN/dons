package fr.uca.dons.identity.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import fr.uca.dons.shared.web.InputValidation;
import fr.uca.dons.shared.web.LoginPage;
import fr.uca.dons.shared.web.RedirectTarget;
import fr.uca.dons.shared.web.RootController;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.net.URI;
import java.util.Locale;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.RememberMeServices;
import org.springframework.security.web.csrf.CsrfAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import org.springframework.web.util.UriComponentsBuilder;

@Controller
class LoginController implements LoginPage {

  private final AuthenticationManager authentication;
  private final RememberMeServices authCookie;
  private final CsrfAuthenticationStrategy csrfRotation;
  private final InputValidation validation;

  LoginController(
      AuthenticationManager authentication,
      RememberMeServices authCookie,
      CsrfTokenRepository csrfTokens,
      InputValidation validation) {
    this.authentication = authentication;
    this.authCookie = authCookie;
    this.csrfRotation = new CsrfAuthenticationStrategy(csrfTokens);
    this.validation = validation;
  }

  // Not a view name: the link builder records a call on a proxy of the return type, and String is
  // final.
  @GetMapping(path = "/login", produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView form(
      @RequestParam(required = false) String ref,
      @RequestParam(required = false) String error,
      Locale locale,
      HttpServletResponse response) {
    // The page holds a CSRF token of one visitor: no cache may keep it.
    response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    response.setHeader(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag());
    return new ModelAndView(
        "identity/login", "page", new LoginView(page(ref, null).toString(), error != null));
  }

  @PostMapping(path = "/login", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
  ResponseEntity<Void> login(
      @RequestParam(required = false) String ref,
      LoginInput input,
      HttpServletRequest request,
      HttpServletResponse response) {
    if (validation.validate(input).hasErrors()) {
      return seeOther(page(ref, ""));
    }
    Authentication user;
    try {
      user =
          authentication.authenticate(
              UsernamePasswordAuthenticationToken.unauthenticated(
                  input.username(), input.password()));
    } catch (AuthenticationException failure) {
      // One answer for every cause: it must not tell an unknown user from a wrong password (S-07).
      return seeOther(page(ref, ""));
    }
    authCookie.loginSuccess(request, response, user);
    // A token that an attacker planted before the login must not stay valid after it.
    csrfRotation.onAuthentication(user, request, response);
    return seeOther(
        RedirectTarget.localPath(ref)
            .map(path -> onThisServer(path, request))
            .orElseGet(() ->
                linkTo(methodOn(RootController.class).resource(null, null, null, null)).toUri()));
  }

  private static URI onThisServer(URI path, HttpServletRequest request) {
    UriComponentsBuilder target =
        ServletUriComponentsBuilder.fromRequestUri(request).replacePath(path.getRawPath());
    try {
      return target.cloneBuilder().replaceQuery(path.getRawQuery()).build(true).toUri();
    } catch (IllegalArgumentException notStrictlyEncoded) {
      // The login already succeeded: a query that the strict check refuses must not turn the
      // answer into an error, so the redirect keeps the path only.
      return target.replaceQuery(null).build(true).toUri();
    }
  }

  @Override
  public URI leadingBackTo(String target) {
    return page(target, null);
  }

  // The page keeps only a target that the login would follow (S-06).
  private static URI page(String ref, String error) {
    String target = RedirectTarget.localPath(ref).map(URI::toString).orElse(null);
    return linkTo(methodOn(LoginController.class).form(target, error, null, null)).toUri();
  }

  private static ResponseEntity<Void> seeOther(URI target) {
    return ResponseEntity.status(HttpStatus.SEE_OTHER)
        .cacheControl(CacheControl.noStore())
        .location(target)
        .build();
  }
}
