package fr.uca.dons.identity.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import fr.uca.dons.shared.web.RootController;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.LogoutHandler;
import org.springframework.security.web.csrf.CsrfLogoutHandler;
import org.springframework.security.web.csrf.CsrfTokenRepository;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.PostMapping;

@Controller
class LogoutController {

  private final LogoutHandler authCookie;
  private final LogoutHandler csrfToken;

  LogoutController(LogoutHandler authCookie, CsrfTokenRepository csrfTokens) {
    this.authCookie = authCookie;
    this.csrfToken = new CsrfLogoutHandler(csrfTokens);
  }

  // Public, so the user is null with no valid login: a browser must still clear an invalid cookie.
  @PostMapping(path = "/logout", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
  ResponseEntity<Void> logout(
      Authentication user, HttpServletRequest request, HttpServletResponse response) {
    authCookie.logout(request, response, user);
    // The token of the session that ends must not serve the next visitor of this browser.
    csrfToken.logout(request, response, user);
    SecurityContextHolder.clearContext();
    return ResponseEntity.status(HttpStatus.SEE_OTHER)
        .cacheControl(CacheControl.noStore())
        .location(linkTo(methodOn(RootController.class).resource(null, null, null, null)).toUri())
        .build();
  }
}
