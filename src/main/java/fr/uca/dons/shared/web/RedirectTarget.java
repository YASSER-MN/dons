package fr.uca.dons.shared.web;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Optional;

/**
 * Reads a redirect target that came with the request. Only a path of this server passes, so that a
 * forged link cannot send a visitor to another site after the login.
 */
public final class RedirectTarget {

  private static final int MAXIMUM_LENGTH = 2000;

  private RedirectTarget() {}

  /** The target as a path with its query, or empty when it could lead to another host. */
  public static Optional<URI> localPath(String target) {
    if (target == null || target.length() > MAXIMUM_LENGTH) {
      return Optional.empty();
    }
    // Browsers drop control characters and read a backslash as a slash: "/\host" and "/<tab>/host"
    // would become "//host", a reference to another host (RFC 3986, section 4.2). A URI holds
    // ASCII characters only (RFC 3986, section 2): another character arrives percent-encoded.
    if (target.chars().anyMatch(c -> c <= ' ' || c >= 0x7f || c == '\\')) {
      return Optional.empty();
    }
    if (!target.startsWith("/") || target.startsWith("//")) {
      return Optional.empty();
    }
    try {
      URI parsed = new URI(target);
      boolean local =
          parsed.getScheme() == null
              && parsed.getRawAuthority() == null
              && parsed.getHost() == null;
      return local ? Optional.of(parsed) : Optional.empty();
    } catch (URISyntaxException notAUri) {
      return Optional.empty();
    }
  }
}
