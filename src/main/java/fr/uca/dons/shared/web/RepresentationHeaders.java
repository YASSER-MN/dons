package fr.uca.dons.shared.web;

import jakarta.servlet.http.HttpServletResponse;
import java.util.Locale;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.http.HttpHeaders;

/**
 * A 304 carries the headers of the 200 (RFC 9110, section 15.4.5), so a handler sets them before it
 * compares the tag.
 */
public final class RepresentationHeaders {

  private RepresentationHeaders() {}

  public static void describe(
      HttpServletResponse response,
      Locale locale,
      String cacheControl,
      String self,
      String otherType) {
    response.setHeader(HttpHeaders.CACHE_CONTROL, cacheControl);
    response.setHeader(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag());
    response.addHeader(HttpHeaders.LINK, alternate(self, otherType));
  }

  /** The relation "alternate" of RFC 8288 to another representation of the same resource. */
  public static String alternate(String self, String otherType) {
    return Link.of(self, IanaLinkRelations.ALTERNATE).withType(otherType).toString();
  }
}
