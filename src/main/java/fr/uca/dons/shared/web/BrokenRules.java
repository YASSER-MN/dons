package fr.uca.dons.shared.web;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Stream;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Component;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;

/**
 * Lists the broken validation rules of an input record in the order of its fields, each with its
 * message from the bundles. A rejected value is never part of the result.
 */
@Component
public class BrokenRules {

  /** One broken rule: the field of the input record and the message in the asked language. */
  public record BrokenRule(String field, String message) {}

  private final MessageSource messages;

  BrokenRules(MessageSource messages) {
    this.messages = messages;
  }

  public List<BrokenRule> of(BindingResult binding, Locale locale) {
    return of(binding.getFieldErrors(), binding.getTarget(), locale);
  }

  public List<String> messagesOf(BindingResult binding, Locale locale) {
    return of(binding, locale).stream().map(BrokenRule::message).toList();
  }

  /**
   * The broken rules of a form record and of its twin, in the order of the form fields. A field
   * that breaks a rule of the form record shows only those, so one value gets one message per
   * limit.
   */
  public List<BrokenRule> of(BindingResult form, BindingResult twin, Locale locale) {
    Stream<FieldError> twinErrors =
        twin.getFieldErrors().stream().filter(error -> !form.hasFieldErrors(error.getField()));
    return of(
        Stream.concat(form.getFieldErrors().stream(), twinErrors).toList(),
        form.getTarget(),
        locale);
  }

  private List<BrokenRule> of(List<FieldError> errors, Object target, Locale locale) {
    RecordComponent[] components = target.getClass().getRecordComponents();
    List<String> fieldOrder =
        components == null
            ? List.of()
            : Arrays.stream(components).map(RecordComponent::getName).toList();
    return errors.stream()
        // Bean Validation reports the broken rules in no fixed order.
        .sorted(
            Comparator.comparingInt((FieldError error) -> fieldOrder.indexOf(error.getField()))
                .thenComparing(FieldError::getCode))
        .map(error -> new BrokenRule(error.getField(), message(error, locale)))
        .toList();
  }

  /**
   * The message of the most specific code that the bundles hold, so that a rule of a field has one
   * message for every input record that carries it.
   */
  private String message(FieldError error, Locale locale) {
    return Arrays.stream(error.getCodes())
        .map(code -> messages.getMessage(code, null, null, locale))
        .filter(Objects::nonNull)
        .findFirst()
        .orElseThrow();
  }
}
