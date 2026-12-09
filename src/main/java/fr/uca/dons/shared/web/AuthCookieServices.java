package fr.uca.dons.shared.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.rememberme.TokenBasedRememberMeServices;

/**
 * The signed authentication cookie: it holds the whole login, so no server keeps a session. An
 * invalid cookie is deleted with exactly one {@code Set-Cookie}, and only for a request that sent
 * it.
 */
class AuthCookieServices extends TokenBasedRememberMeServices {

  private static final Duration VALIDITY = Duration.ofDays(7);

  private static final String CANCELLED = AuthCookieServices.class.getName() + ".cancelled";

  AuthCookieServices(String key, UserDetailsService accounts) {
    super(key, accounts);
    setCookieName(Credentials.AUTH_COOKIE);
    setTokenValiditySeconds(Math.toIntExact(VALIDITY.toSeconds()));
    setCookieCustomizer(cookie -> cookie.setAttribute("SameSite", "Lax"));
  }

  /**
   * Only the login form issues the cookie. The HTTP Basic filter reports each of its calls as a
   * login: a call that names the parameter would get a cookie that nobody asked a form for.
   */
  @Override
  protected boolean rememberMeRequested(HttpServletRequest request, String parameter) {
    return request.getHeader(HttpHeaders.AUTHORIZATION) == null
        && super.rememberMeRequested(request, parameter);
  }

  /**
   * A failed HTTP Basic call cancels the cookie also when the request sent none, and the error
   * dispatch of a 401 passes through the cookie filter a second time.
   */
  @Override
  protected void cancelCookie(HttpServletRequest request, HttpServletResponse response) {
    if (!Credentials.hasAuthCookie(request) || request.getAttribute(CANCELLED) != null) {
      return;
    }
    request.setAttribute(CANCELLED, Boolean.TRUE);
    super.cancelCookie(request, response);
  }
}
