package fr.uca.dons.shared.web;

import java.util.Arrays;
import org.springframework.core.Conventions;
import org.springframework.core.MethodParameter;
import org.springframework.stereotype.Component;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindingResult;
import org.springframework.validation.SmartValidator;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;

/**
 * Bean Validation of a request body that the handler calls itself. RFC 9110, section 13.2.1,
 * evaluates the preconditions before the content is processed, so such a body binds with no
 * {@code @Valid}.
 */
@Component
public class InputValidation {

  private final SmartValidator validator;

  InputValidation(SmartValidator validator) {
    this.validator = validator;
  }

  /** Throws the exception that {@code ApiErrorAdvice} renders as 422 when a rule is broken. */
  public void requireValid(Object input, NativeWebRequest request)
      throws MethodArgumentNotValidException {
    requireNoErrors(validate(input), request);
  }

  /**
   * Throws the exception that {@code ApiErrorAdvice} renders as 422 when the binding holds an
   * error, so a handler can add the errors of its own rules to those of Bean Validation.
   */
  public void requireNoErrors(BindingResult binding, NativeWebRequest request)
      throws MethodArgumentNotValidException {
    if (binding.hasErrors()) {
      throw refusal(binding, request);
    }
  }

  /** The exception that {@code ApiErrorAdvice} renders as 422, for a binding with an error. */
  public MethodArgumentNotValidException refusal(BindingResult binding, NativeWebRequest request) {
    return new MethodArgumentNotValidException(bodyParameter(request), binding);
  }

  /**
   * The broken rules of the input, under the object name of its type, so the message keys are
   * {@code <Constraint>.<objectName>.<field>}.
   */
  public BindingResult validate(Object input) {
    BindingResult binding =
        new BeanPropertyBindingResult(input, Conventions.getVariableName(input));
    validator.validate(input, binding);
    return binding;
  }

  // The exception reads the index and the method of its parameter in getMessage, so it needs one.
  private static MethodParameter bodyParameter(NativeWebRequest request) {
    HandlerMethod handler =
        (HandlerMethod)
            request.getAttribute(
                HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
    return Arrays.stream(handler.getMethodParameters())
        .filter(parameter -> parameter.hasParameterAnnotation(RequestBody.class))
        .findFirst()
        .orElseThrow();
  }
}
