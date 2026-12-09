package fr.uca.dons.shared.web;

import java.util.Map;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** A resource with two JSON representations and no HTML page. */
@TestComponent
@RestController
public class JsonOnlyController {

  static final String PATH = "/json-only";

  @GetMapping(
      path = PATH,
      produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
  Map<String, String> show() {
    return Map.of();
  }
}
