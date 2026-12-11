package fr.uca.dons.shared.web;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.http.HttpHeaders;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Handlers that fail after they set a public cache policy and the headers of a representation. Only
 * the tests that import it have it: the component scan skips a test component.
 */
@TestComponent
@RestController
public class FailingController {

  static final String PATH = "/failing-handler";
  static final String REFUSING_PATH = "/refusing-handler";
  static final String SECRET = "detail-that-must-not-leave-the-server";

  @GetMapping(PATH)
  String fail(HttpServletResponse response) {
    describeARepresentation(response);
    throw new IllegalStateException(SECRET);
  }

  /**
   * The security chain answers: 401, or the redirect to the login page for a browser, with no
   * credentials; 403 to an authenticated user.
   */
  @GetMapping(REFUSING_PATH)
  String refuse(HttpServletResponse response) {
    describeARepresentation(response);
    throw new AccessDeniedException(SECRET);
  }

  private static void describeARepresentation(HttpServletResponse response) {
    response.setHeader(HttpHeaders.CACHE_CONTROL, "public, max-age=300");
    response.setHeader(HttpHeaders.ETAG, "\"representation-of-the-failed-handler\"");
    response.setHeader(HttpHeaders.LAST_MODIFIED, "Tue, 01 Dec 2026 10:00:00 GMT");
    response.setHeader(HttpHeaders.LINK, "</failing-handler>; rel=\"self\"");
    response.setHeader(HttpHeaders.CONTENT_LOCATION, "/failing-handler");
    response.setHeader(HttpHeaders.LOCATION, "/failing-handler");
    response.setHeader(HttpHeaders.CONTENT_LANGUAGE, "en");
  }
}
