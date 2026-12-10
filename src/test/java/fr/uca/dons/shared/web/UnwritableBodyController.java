package fr.uca.dons.shared.web;

import org.springframework.boot.test.context.TestComponent;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * A handler whose body cannot be written: the JSON converter fails after the handler returned. Only
 * the tests that import it have it.
 */
@TestComponent
@RestController
public class UnwritableBodyController {

  static final String PATH = "/unwritable-body";
  static final String MARKER = "accessor-that-cannot-be-read";

  record Unwritable(String text) {

    @Override
    public String text() {
      throw new IllegalStateException(MARKER);
    }
  }

  @GetMapping(path = PATH, produces = MediaType.APPLICATION_JSON_VALUE)
  Unwritable body() {
    return new Unwritable("text");
  }
}
