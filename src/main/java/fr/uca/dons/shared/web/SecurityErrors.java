package fr.uca.dons.shared.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Answers a request that the security chain refuses. The chain runs outside Spring MVC, so this
 * class sends the status to the server: the error dispatch reaches {@link ServerErrorController}
 * and the two error renderers, with the locale and the headers of every other error.
 */
@Component
class SecurityErrors implements AuthenticationEntryPoint, AccessDeniedHandler {

  /** RFC 7617, section 2.1: the charset parameter asks the client to encode in UTF-8. */
  private static final String CHALLENGE = "Basic realm=\"dons\", charset=\"UTF-8\"";

  /** A client with no preference gets the first type: the problem document. */
  private static final List<MediaType> ERROR_TYPES =
      List.of(MediaType.APPLICATION_PROBLEM_JSON, MediaType.TEXT_HTML);

  private final Representations representations;
  private final LoginPage loginPage;

  SecurityErrors(Representations representations, LoginPage loginPage) {
    this.representations = representations;
    this.loginPage = loginPage;
  }

  /** The status only: a message text would reach the error attributes of the server. */
  @Override
  public void commence(
      HttpServletRequest request, HttpServletResponse response, AuthenticationException failure)
      throws IOException {
    if (canLogInAndComeBack(request)) {
      ErrorHeaders.removeHandlerHeaders(response);
      response.setStatus(HttpStatus.SEE_OTHER.value());
      response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
      response.setHeader(HttpHeaders.LOCATION, loginPage.leadingBackTo(target(request)).toString());
      return;
    }
    response.setHeader(HttpHeaders.WWW_AUTHENTICATE, CHALLENGE);
    response.sendError(HttpStatus.UNAUTHORIZED.value());
  }

  @Override
  public void handle(
      HttpServletRequest request, HttpServletResponse response, AccessDeniedException refusal)
      throws IOException {
    response.sendError(HttpStatus.FORBIDDEN.value());
  }

  // A browser can show the login form for a read or a form POST. A request with an Authorization
  // header chose HTTP Basic.
  private boolean canLogInAndComeBack(HttpServletRequest request) {
    return (isRead(request) || SecurityConfig.isFormPost(request))
        && request.getHeader(HttpHeaders.AUTHORIZATION) == null
        && representations
            .select(new ServletWebRequest(request), ERROR_TYPES)
            .filter(MediaType.TEXT_HTML::equals)
            .isPresent();
  }

  private static boolean isRead(HttpServletRequest request) {
    return HttpMethod.GET.matches(request.getMethod())
        || HttpMethod.HEAD.matches(request.getMethod());
  }

  /**
   * The path and the query of a read as the client sent them, still encoded. A query that is not
   * validly encoded is left out: the visitor comes back to the path. A redirect does not repeat a
   * form POST: the visitor comes back to the path, whose GET shows the form.
   */
  private static String target(HttpServletRequest request) {
    UriComponentsBuilder path = UriComponentsBuilder.fromPath(request.getRequestURI());
    if (!isRead(request)) {
      return path.build().toUriString();
    }
    try {
      return path.cloneBuilder().query(request.getQueryString()).build(true).toUriString();
    } catch (IllegalArgumentException invalidEncoding) {
      return path.build().toUriString();
    }
  }
}
