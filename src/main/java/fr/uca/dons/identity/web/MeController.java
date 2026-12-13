package fr.uca.dons.identity.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import fr.uca.dons.identity.application.AuthenticatedUser;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
class MeController {

  // The security chain lets only an authenticated user reach this handler.
  @GetMapping("/me")
  ResponseEntity<Void> profile(@AuthenticationPrincipal AuthenticatedUser user) {
    // 307 and not 301 or 308: the target depends on who asks, so no client may remember it.
    return ResponseEntity.status(HttpStatus.TEMPORARY_REDIRECT)
        .header(HttpHeaders.CACHE_CONTROL, "private, no-store")
        .location(
            linkTo(methodOn(UserController.class).show(user.id(), null, null, null, null, null))
                .toUri())
        .build();
  }
}
