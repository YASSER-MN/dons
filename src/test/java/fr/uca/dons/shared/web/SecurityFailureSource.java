package fr.uca.dons.shared.web;

import org.springframework.boot.test.context.TestComponent;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Handlers that throw the two security exceptions, as an application service does when it refuses a
 * user. Only the tests that import it have it.
 */
@TestComponent
@RestController
public class SecurityFailureSource {

  static final String REFUSED = "/refused-by-handler";
  static final String UNAUTHENTICATED = "/unauthenticated-by-handler";

  @GetMapping(REFUSED)
  String refuse() {
    throw new AccessDeniedException(FailingController.SECRET);
  }

  @GetMapping(UNAUTHENTICATED)
  String unauthenticated() {
    throw new BadCredentialsException(FailingController.SECRET);
  }
}
