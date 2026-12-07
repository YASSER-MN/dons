package fr.uca.dons.shared.web;

import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * A handler that fails after it set a public cache policy. Only the tests that import it have it:
 * the component scan skips a test component.
 */
@TestComponent
@RestController
public class FailingController {

  static final String PATH = "/failing-handler";
  static final String SECRET = "detail-that-must-not-leave-the-server";

  @GetMapping(PATH)
  String fail(HttpServletResponse response) {
    response.setHeader(HttpHeaders.CACHE_CONTROL, "public, max-age=300");
    throw new IllegalStateException(SECRET);
  }
}
