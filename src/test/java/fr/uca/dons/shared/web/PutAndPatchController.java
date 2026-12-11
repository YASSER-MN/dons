package fr.uca.dons.shared.web;

import org.springframework.boot.test.context.TestComponent;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;

/** A resource that takes a JSON body on PUT and a merge patch on PATCH. */
@TestComponent
@RestController
public class PutAndPatchController {

  static final String PATH = "/put-and-patch";

  /** RFC 7396, section 4. */
  static final String MERGE_PATCH = "application/merge-patch+json";

  @PutMapping(path = PATH, consumes = MediaType.APPLICATION_JSON_VALUE)
  ResponseEntity<Void> replace() {
    return ResponseEntity.noContent().build();
  }

  @PatchMapping(path = PATH, consumes = MERGE_PATCH)
  ResponseEntity<Void> patch() {
    return ResponseEntity.noContent().build();
  }
}
