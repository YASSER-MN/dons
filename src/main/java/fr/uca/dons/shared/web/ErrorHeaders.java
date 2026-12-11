package fr.uca.dons.shared.web;

import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpHeaders;

final class ErrorHeaders {

  /** They describe the representation of the handler, not the error that replaces it. */
  private static final List<String> HANDLER_HEADERS =
      List.of(
          HttpHeaders.ETAG,
          HttpHeaders.LAST_MODIFIED,
          HttpHeaders.LINK,
          HttpHeaders.CONTENT_LOCATION,
          HttpHeaders.LOCATION,
          HttpHeaders.CONTENT_LANGUAGE);

  private ErrorHeaders() {}

  /**
   * Set on the servlet response: a response entity can replace a header of the failed handler but
   * not remove it, and the HTML error has no entity. Tomcat removes a header that is set to null
   * (coyote {@code Response.setHeader}).
   */
  static void removeHandlerHeaders(HttpServletResponse response) {
    for (String name : HANDLER_HEADERS) {
      response.setHeader(name, null);
    }
  }

  static void replaceHandlerHeaders(HttpServletResponse response, Locale locale) {
    removeHandlerHeaders(response);
    response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    response.setHeader(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag());
  }
}
