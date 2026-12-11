package fr.uca.dons.support;

import java.util.Map;

/**
 * The four security headers of requirement S-10 and the {@code Permissions-Policy} that the
 * application also writes, with the values that every answer carries.
 */
public final class SecurityHeaderValues {

  public static final Map<String, String> ON_EVERY_ANSWER =
      Map.of(
          "Content-Security-Policy",
          "default-src 'self'; img-src 'self' data:; object-src 'none'; base-uri 'none';"
              + " form-action 'self'; frame-ancestors 'none'",
          "X-Content-Type-Options",
          "nosniff",
          "X-Frame-Options",
          "DENY",
          "Referrer-Policy",
          "strict-origin-when-cross-origin",
          "Permissions-Policy",
          "geolocation=(), camera=(), microphone=()");

  /** The proxy that ends TLS writes this header, never the application. */
  public static final String WRITTEN_BY_THE_PROXY = "Strict-Transport-Security";

  private SecurityHeaderValues() {}
}
