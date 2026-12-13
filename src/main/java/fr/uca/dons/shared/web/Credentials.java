package fr.uca.dons.shared.web;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;

/** What the application reads as a credential in a request, valid or not. */
public final class Credentials {

  static final String AUTH_COOKIE = "dons-auth";

  /** The Cache-Control of every response that depends on the user. */
  public static final String PRIVATE_POLICY = "private, no-cache";

  private Credentials() {}

  static boolean hasAuthCookie(HttpServletRequest request) {
    Cookie[] cookies = request.getCookies();
    if (cookies == null) {
      return false;
    }
    for (Cookie cookie : cookies) {
      if (cookie.getName().equals(AUTH_COOKIE)) {
        return true;
      }
    }
    return false;
  }

  /** A response to such a request may depend on the user: a shared cache must not store it. */
  public static boolean arePresentIn(HttpServletRequest request) {
    return request.getHeader(HttpHeaders.AUTHORIZATION) != null || hasAuthCookie(request);
  }

  /** The Cache-Control of a public resource: its anonymous policy only for a request with none. */
  public static String cachePolicy(HttpServletRequest request, String anonymousPolicy) {
    return arePresentIn(request) ? PRIVATE_POLICY : anonymousPolicy;
  }
}
