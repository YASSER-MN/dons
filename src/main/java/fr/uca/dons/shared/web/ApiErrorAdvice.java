package fr.uca.dons.shared.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.servlet.support.RequestContextUtils;

/**
 * Answers each error with a problem document (RFC 9457) when the client does not prefer HTML. It
 * holds the status, a title and, for a validation problem, the name of each invalid member: no
 * value and no other detail of the failure leaves the server.
 */
@RestControllerAdvice
class ApiErrorAdvice extends ResponseEntityExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(ApiErrorAdvice.class);

  private final ErrorTitles titles;
  private final MessageSource messages;
  private final BrokenRules brokenRules;

  ApiErrorAdvice(ErrorTitles titles, MessageSource messages, BrokenRules brokenRules) {
    this.titles = titles;
    this.messages = messages;
    this.brokenRules = brokenRules;
  }

  /**
   * Thrown again: the exception leaves Spring MVC and the security chain answers 401 or 403 with
   * {@link SecurityErrors}.
   */
  @ExceptionHandler({AccessDeniedException.class, AuthenticationException.class})
  void passToTheSecurityChain(RuntimeException refusal) {
    throw refusal;
  }

  @ExceptionHandler(Exception.class)
  ResponseEntity<Object> unexpected(Exception exception, WebRequest request) {
    HttpStatusCode status = ErrorStatus.of(exception);
    if (status.is5xxServerError()) {
      log.error("A handler failed", exception);
    }
    return createResponseEntity(null, new HttpHeaders(), status, request);
  }

  // Each exception that the base class routes and this class does not override, every
  // ErrorResponseException included, passes here: its status comes from the one shared rule.
  @Override
  protected ResponseEntity<Object> handleExceptionInternal(
      Exception exception,
      Object body,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    return super.handleExceptionInternal(
        exception, body, headers, ErrorStatus.of(exception), request);
  }

  /**
   * A body that parses and breaks a rule of its input record. The document has its own problem
   * type, because an extension member belongs to a type (RFC 9457, section 3.2).
   */
  @Override
  protected ResponseEntity<Object> handleMethodArgumentNotValid(
      MethodArgumentNotValidException exception,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    Locale locale = locale(request);
    List<InvalidMember> errors =
        brokenRules.of(exception.getBindingResult(), locale).stream()
            .map(rule -> new InvalidMember("#/" + rule.field(), rule.message()))
            .toList();

    ProblemDetail problem = ProblemDetail.forStatus(ErrorStatus.of(exception));
    problem.setType(
        linkTo(
                methodOn(ProblemTypeController.class)
                    .page(ProblemTypeController.VALIDATION, null, null, null))
            .toUri());
    problem.setTitle(messages.getMessage("problem.validation.title", null, locale));
    problem.setProperty("errors", errors);
    return answer(problem, headers, request);
  }

  @Override
  protected ResponseEntity<Object> createResponseEntity(
      Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
    ProblemDetail problem = ProblemDetail.forStatus(status);
    problem.setTitle(titles.of(status, locale(request)));
    return answer(problem, headers, request);
  }

  private static Locale locale(WebRequest request) {
    return RequestContextUtils.getLocale(((ServletWebRequest) request).getRequest());
  }

  private static ResponseEntity<Object> answer(
      ProblemDetail problem, HttpHeaders headers, WebRequest request) {
    ServletWebRequest servlet = (ServletWebRequest) request;
    Locale locale = locale(request);
    HttpStatusCode status = HttpStatusCode.valueOf(problem.getStatus());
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
      added.addAll(HttpHeaders.LINK, AlternateLinks.of(servlet.getRequest(), headers));
    }
    return ResponseEntity.status(status)
        .headers(added)
        .contentType(MediaType.APPLICATION_PROBLEM_JSON)
        .body(problem);
  }
}
