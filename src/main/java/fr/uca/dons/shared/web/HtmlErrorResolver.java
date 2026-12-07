package fr.uca.dons.shared.web;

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
  private final ErrorTitles titles;

  HtmlErrorResolver(Representations representations, TemplateLambdas lambdas, ErrorTitles titles) {
    this.representations = representations;
    this.lambdas = lambdas;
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
    boolean prefersHtml =
        representations
            .select(new ServletWebRequest(request), ERROR_TYPES)
            .filter(MediaType.TEXT_HTML::equals)
            .isPresent();
    if (!prefersHtml) {
      return null;
    }
    HttpStatusCode status = HttpStatus.INTERNAL_SERVER_ERROR;
    if (failure instanceof ErrorResponse known) {
      status = known.getStatusCode();
      Set<HttpMethod> handled = known.getHeaders().getAllow();
      if (!handled.isEmpty()) {
        HttpHeaders allow = new HttpHeaders();
        allow.setAllow(AllowedMethods.complete(handled));
        response.setHeader(HttpHeaders.ALLOW, allow.getFirst(HttpHeaders.ALLOW));
      }
    } else {
      log.error("A handler failed", failure);
    }
    Locale locale = RequestContextUtils.getLocale(request);
    response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    response.setHeader(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag());

    // The model attributes of a controller advice do not run for an exception resolver.
    ModelAndView page = new ModelAndView("error/error", lambdas.forLocale(locale));
    page.addObject("page", new ErrorView(status.value(), titles.of(status, locale)));
    page.setStatus(status);
    return page;
  }
}
