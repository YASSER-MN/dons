package fr.uca.dons.listing.web;

import fr.uca.dons.shared.web.Credentials;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Locale;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.http.HttpHeaders;

/**
 * A 304 carries the headers of the 200 (RFC 9110, section 15.4.5), so a handler sets them before it
 * compares the tag.
 */
final class RepresentationHeaders {

  private RepresentationHeaders() {}

  static void describe(
      HttpServletRequest request,
      HttpServletResponse response,
      Locale locale,
      String self,
      String otherType,
      String anonymousPolicy) {
    response.setHeader(
        HttpHeaders.CACHE_CONTROL, Credentials.cachePolicy(request, anonymousPolicy));
    response.setHeader(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag());
    response.addHeader(HttpHeaders.LINK, alternate(self, otherType));
  }

  static String alternate(String self, String otherType) {
    return Link.of(self, IanaLinkRelations.ALTERNATE).withType(otherType).toString();
  }
}
