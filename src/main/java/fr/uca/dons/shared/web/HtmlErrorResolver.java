package fr.uca.dons.shared.web;

import fr.uca.dons.shared.CurrentUser;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Component;
import org.springframework.web.ErrorResponse;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.support.RequestContextUtils;

/**
 * Answers each error with the HTML error page when the client prefers HTML, and leaves the error to
 * the problem documents of {@link ApiErrorAdvice} in every other case.
 */
@Component
class HtmlErrorResolver implements HandlerExceptionResolver, Ordered {

  private static final Logger log = LoggerFactory.getLogger(HtmlErrorResolver.class);

  /** A client with no preference gets the first type: the problem document. */
  private static final List<MediaType> ERROR_TYPES =
      List.of(MediaType.APPLICATION_PROBLEM_JSON, MediaType.TEXT_HTML);

  private final Representations representations;
  private final TemplateLambdas lambdas;
  private final Headers headers;
  private final ErrorTitles titles;

  HtmlErrorResolver(
      Representations representations,
      TemplateLambdas lambdas,
      Headers headers,
      ErrorTitles titles) {
    this.representations = representations;
    this.lambdas = lambdas;
    this.headers = headers;
    this.titles = titles;
  }

  /** Before the resolvers of Spring MVC (order 0), which call the exception handler methods. */
  @Override
  public int getOrder() {
    return -1;
  }

  @Override
  public ModelAndView resolveException(
      HttpServletRequest request, HttpServletResponse response, Object handler, Exception failure) {
    // Left unresolved: Spring MVC throws it again and the security chain answers 401 or 403.
    if (failure instanceof AccessDeniedException || failure instanceof AuthenticationException) {
      return null;
    }
    HttpStatusCode status = ErrorStatus.of(failure);
    logServerFailure(status, request, failure);
    boolean prefersHtml =
        representations
            .select(new ServletWebRequest(request), ERROR_TYPES)
            .filter(MediaType.TEXT_HTML::equals)
            .isPresent();
    if (!prefersHtml) {
      return null;
    }
    Locale locale = RequestContextUtils.getLocale(request);
    ErrorHeaders.replaceHandlerHeaders(response, locale);
    if (failure instanceof ErrorResponse known) {
      copyHeadersOfTheError(known, status, request, response);
    }

    // The model attributes of a controller advice do not run for an exception resolver.
    HeaderView header = headers.withoutCurrentItem(readerOf(request));
    ModelAndView page = new ModelAndView("error/page", lambdas.forPage(locale, header));
    page.addObject("page", new ErrorView(status.value(), titles.of(status, locale)));
    page.setStatus(status);
    return page;
  }

  private static CurrentUser readerOf(HttpServletRequest request) {
    return request.getUserPrincipal() instanceof Authentication authentication
        ? (CurrentUser) authentication.getPrincipal()
        : null;
  }

  /**
   * Tomcat already logs a failure that leads to the error dispatch, with its cause. The line holds
   * the method and the path as sent: the query, the headers and the body stay out of the log.
   */
  private static void logServerFailure(
      HttpStatusCode status, HttpServletRequest request, Exception failure) {
    if (status.is5xxServerError() && request.getDispatcherType() != DispatcherType.ERROR) {
      log.error("A handler failed: {} {}", request.getMethod(), request.getRequestURI(), failure);
    }
  }

  private static void copyHeadersOfTheError(
      ErrorResponse known,
      HttpStatusCode status,
      HttpServletRequest request,
      HttpServletResponse response) {
    Set<HttpMethod> handled = known.getHeaders().getAllow();
    if (!handled.isEmpty()) {
      HttpHeaders allow = new HttpHeaders();
      allow.setAllow(AllowedMethods.complete(handled));
      response.setHeader(HttpHeaders.ALLOW, allow.getFirst(HttpHeaders.ALLOW));
    }
    if (status.value() == HttpStatus.NOT_ACCEPTABLE.value()) {
      AlternateLinks.of(request, known.getHeaders())
          .forEach(link -> response.addHeader(HttpHeaders.LINK, link));
    }
    ErrorHeaders.copyLinks(known.getHeaders(), response::addHeader);
    ErrorHeaders.copyUnsupportedTypeHeaders(status, known.getHeaders(), response::addHeader);
  }
}
