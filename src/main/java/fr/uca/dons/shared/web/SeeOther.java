package fr.uca.dons.shared.web;

import jakarta.servlet.http.HttpServletResponse;
import java.net.URI;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/**
 * The 303 that ends a form POST or leads a browser to the login page. It follows a request that may
 * have changed state or carried a token of one visitor, so no cache may keep it.
 */
public final class SeeOther {

  private static final HttpStatus STATUS = HttpStatus.SEE_OTHER;
  private static final CacheControl CACHE_CONTROL = CacheControl.noStore();

  private SeeOther() {}

  public static ResponseEntity<Void> to(URI location) {
    return ResponseEntity.status(STATUS)
        .cacheControl(CACHE_CONTROL)
        .header(HttpHeaders.LOCATION, location.toASCIIString())
        .build();
  }

  public static void write(String location, HttpServletResponse response) {
    response.setStatus(STATUS.value());
    response.setHeader(HttpHeaders.CACHE_CONTROL, CACHE_CONTROL.getHeaderValue());
    response.setHeader(HttpHeaders.LOCATION, location);
  }
}
