package fr.uca.dons.shared.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.context.request.NativeWebRequest;

@Controller
class StyleController {

  private static final String CONTENT_TYPE = "text/css;charset=UTF-8";

  /** The stylesheet has no stored state, so its tag carries the version 0. */
  private static final long VERSION = 0;

  private final Validators validators;
  private final String stylesheet;

  StyleController(Validators validators) throws IOException {
    this.validators = validators;
    this.stylesheet =
        new ClassPathResource("stylesheet/style.css").getContentAsString(StandardCharsets.UTF_8);
  }

  @GetMapping(path = "/style", produces = CONTENT_TYPE)
  ResponseEntity<String> stylesheet(
      Locale locale,
      NativeWebRequest request,
      HttpServletRequest servletRequest,
      HttpServletResponse response) {
    response.setHeader(
        HttpHeaders.CACHE_CONTROL, Credentials.cachePolicy(servletRequest, "no-cache"));
    response.setHeader(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag());
    MediaType type = MediaType.parseMediaType(CONTENT_TYPE);
    if (request.checkNotModified(validators.strong(VERSION, stylesheet, type, locale))) {
      return null;
    }
    return ResponseEntity.ok().contentType(type).body(stylesheet);
  }
}
