package fr.uca.dons.shared.web;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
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
    RecordComponent[] components = binding.getTarget().getClass().getRecordComponents();
    List<String> fieldOrder =
        components == null
            ? List.of()
            : Arrays.stream(components).map(RecordComponent::getName).toList();
    return binding.getFieldErrors().stream()
        // Bean Validation reports the broken rules in no fixed order.
        .sorted(
            Comparator.comparingInt((FieldError error) -> fieldOrder.indexOf(error.getField()))
                .thenComparing(FieldError::getCode))
        .map(error ->
            new BrokenRule(
                error.getField(), messages.getMessage(error.getCodes()[0], null, locale)))
        .toList();
  }
}
