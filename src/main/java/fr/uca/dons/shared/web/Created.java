package fr.uca.dons.shared.web;

import java.net.URI;
import java.util.Locale;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * The tag of a 201 describes the new representation (RFC 9110, sections 8.8 and 15.3.2), so the
 * client can write it with If-Match and no read first. No Content-Location: the body is not the
 * collection that took the request.
 */
public final class Created {

  private Created() {}

  public static ResponseEntity.BodyBuilder of(
      URI location, MediaType selected, String entityTag, Locale locale) {
    return ResponseEntity.created(location)
        .contentType(selected)
        .cacheControl(CacheControl.noStore())
        .eTag(entityTag)
        .header(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag());
  }
}
