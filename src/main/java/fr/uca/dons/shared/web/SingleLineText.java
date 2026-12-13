package fr.uca.dons.shared.web;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Text of one line, such as a title or a name: no control character, no line break. */
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = SingleLineText.Check.class)
public @interface SingleLineText {

  String message() default "{fr.uca.dons.shared.web.SingleLineText.message}";

  Class<?>[] groups() default {};

  Class<? extends Payload>[] payload() default {};

  class Check implements ConstraintValidator<SingleLineText, String> {

    @Override
    public boolean isValid(String text, ConstraintValidatorContext context) {
      return text == null || TextCharacters.isSingleLine(text);
    }
  }
}
