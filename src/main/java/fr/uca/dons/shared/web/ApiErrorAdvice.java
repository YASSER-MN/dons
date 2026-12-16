package fr.uca.dons.shared.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Locale;
import java.util.Set;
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

  private final ErrorTitles titles;
  private final ProblemTypes problemTypes;
  private final BrokenRules brokenRules;

  ApiErrorAdvice(ErrorTitles titles, ProblemTypes problemTypes, BrokenRules brokenRules) {
    this.titles = titles;
    this.problemTypes = problemTypes;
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
    return createResponseEntity(null, new HttpHeaders(), ErrorStatus.of(exception), request);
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
    Class<?> input = exception.getBindingResult().getTarget().getClass();
    List<InvalidMember> errors =
        brokenRules.of(exception.getBindingResult(), locale).stream()
            .map(rule -> new InvalidMember(pointer(input, rule.field()), rule.message()))
            .toList();

    ProblemDetail problem =
        problemTypes.of(ErrorStatus.of(exception), ProblemTypes.VALIDATION, locale);
    problem.setProperty("errors", errors);
    return answer(problem, headers, request);
  }

  /**
   * The place of a field in the request document (RFC 6901). Spring names an entry of a list {@code
   * field[1]}, and a pointer names it {@code /field/1}.
   */
  private static String pointer(Class<?> input, String field) {
    String[] steps = field.split("[\\[\\]]");
    steps[0] = member(input, steps[0]);
    return "#/" + String.join("/", steps);
  }

  /** A record component cannot take every member name, `notify` among them. */
  private static String member(Class<?> input, String field) {
    try {
      JsonProperty renamed = input.getDeclaredField(field).getAnnotation(JsonProperty.class);
      return renamed == null ? field : renamed.value();
    } catch (NoSuchFieldException notAField) {
      return field;
    }
  }

  /** A problem document with a type comes from {@link ProblemTypes} and goes out as it is. */
  @Override
  protected ResponseEntity<Object> createResponseEntity(
      Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
    if (body instanceof ProblemDetail typed && typed.getType() != null) {
      return answer(typed, headers, request);
    }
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
    HttpStatusCode status = HttpStatusCode.valueOf(problem.getStatus());
    ErrorHeaders.replaceHandlerHeaders(servlet.getResponse(), locale(request));

    HttpHeaders added = new HttpHeaders();
    Set<HttpMethod> handled = headers.getAllow();
    if (!handled.isEmpty()) {
      added.setAllow(AllowedMethods.complete(handled));
    }
    if (status.value() == HttpStatus.NOT_ACCEPTABLE.value()) {
      added.addAll(HttpHeaders.LINK, AlternateLinks.of(servlet.getRequest(), headers));
    }
    ErrorHeaders.copyLinks(headers, added::add);
    ErrorHeaders.copyUnsupportedTypeHeaders(status, headers, added::add);
    return ResponseEntity.status(status)
        .headers(added)
        .contentType(MediaType.APPLICATION_PROBLEM_JSON)
        .body(problem);
  }
}
