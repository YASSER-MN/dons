package fr.uca.dons.shared.web;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Text of several lines, such as a description: tab and line breaks, no other control. */
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = MultiLineText.Check.class)
public @interface MultiLineText {

  String message() default "{fr.uca.dons.shared.web.MultiLineText.message}";

  Class<?>[] groups() default {};

  Class<? extends Payload>[] payload() default {};

  class Check implements ConstraintValidator<MultiLineText, String> {

    @Override
    public boolean isValid(String text, ConstraintValidatorContext context) {
      return text == null || TextCharacters.isMultiLine(text);
    }
  }
}
