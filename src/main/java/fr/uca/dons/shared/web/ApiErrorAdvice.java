package fr.uca.dons.shared.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Locale;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.support.RequestContextUtils;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * Answers each error with a problem document (RFC 9457) when the client does not prefer HTML. The
 * document holds the status and a title only: no detail of the failure leaves the server.
 */
@RestControllerAdvice
class ApiErrorAdvice extends ResponseEntityExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(ApiErrorAdvice.class);

  private final ErrorTitles titles;

  ApiErrorAdvice(ErrorTitles titles) {
    this.titles = titles;
  }

  @ExceptionHandler(Exception.class)
  ResponseEntity<Object> unexpected(Exception exception, WebRequest request) {
    log.error("A handler failed", exception);
    return createResponseEntity(null, new HttpHeaders(), HttpStatus.INTERNAL_SERVER_ERROR, request);
  }

  @Override
  protected ResponseEntity<Object> createResponseEntity(
      Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
    ServletWebRequest servlet = (ServletWebRequest) request;
    Locale locale = RequestContextUtils.getLocale(servlet.getRequest());
    HttpServletResponse response = servlet.getResponse();
    // Set on the servlet response: a value of the response entity would be added to the value
    // that a handler set before it failed.
    response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    response.setHeader(HttpHeaders.CONTENT_LANGUAGE, locale.toLanguageTag());

    HttpHeaders added = new HttpHeaders();
    Set<HttpMethod> handled = headers.getAllow();
    if (!handled.isEmpty()) {
      added.setAllow(AllowedMethods.complete(handled));
    }
    if (status.value() == HttpStatus.NOT_ACCEPTABLE.value()) {
      // The exception lists the media types of the resource in an Accept header.
      for (MediaType type : headers.getAccept()) {
        added.add(HttpHeaders.LINK, alternate(servlet.getRequest(), type));
      }
    }
    ProblemDetail problem = ProblemDetail.forStatus(status);
    problem.setTitle(titles.of(status, locale));
    return ResponseEntity.status(status)
        .headers(added)
        .contentType(MediaType.APPLICATION_PROBLEM_JSON)
        .body(problem);
  }

  private static String alternate(HttpServletRequest request, MediaType type) {
    String url = ServletUriComponentsBuilder.fromRequestUri(request).toUriString();
    return Link.of(url, IanaLinkRelations.ALTERNATE).withType(type.toString()).toString();
  }
}
