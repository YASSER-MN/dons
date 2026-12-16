package fr.uca.dons.shared.web;

import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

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

  private static final List<String> UNSUPPORTED_TYPE_HEADERS =
      List.of(HttpHeaders.ACCEPT, HttpHeaders.ACCEPT_PATCH);

  private ErrorHeaders() {}

  /**
   * A 415 names the types that the resource takes (RFC 9110, section 15.5.16), and on a PATCH the
   * patch formats (RFC 5789, section 2.2).
   */
  static void copyUnsupportedTypeHeaders(
      HttpStatusCode status, HttpHeaders ofTheError, BiConsumer<String, String> target) {
    if (status.value() != HttpStatus.UNSUPPORTED_MEDIA_TYPE.value()) {
      return;
    }
    for (String name : UNSUPPORTED_TYPE_HEADERS) {
      ofTheError.getOrEmpty(name).forEach(value -> target.accept(name, value));
    }
  }

  /** The links that the error itself carries, not those of the failed handler. */
  static void copyLinks(HttpHeaders ofTheError, BiConsumer<String, String> target) {
    ofTheError.getOrEmpty(HttpHeaders.LINK).forEach(link -> target.accept(HttpHeaders.LINK, link));
  }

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
