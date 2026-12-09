package fr.uca.dons.identity.web;

import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.nio.charset.StandardCharsets;

// bcrypt reads 72 bytes of a password and the encoder refuses a longer one, so the rule runs
// before the password is hashed.
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = MaxUtf8Bytes.Check.class)
@interface MaxUtf8Bytes {

  int value();

  String message() default "{fr.uca.dons.identity.web.MaxUtf8Bytes.message}";

  Class<?>[] groups() default {};

  Class<? extends Payload>[] payload() default {};

  class Check implements ConstraintValidator<MaxUtf8Bytes, String> {

    private int limit;

    @Override
    public void initialize(MaxUtf8Bytes rule) {
      limit = rule.value();
    }

    @Override
    public boolean isValid(String text, ConstraintValidatorContext context) {
      return text == null || text.getBytes(StandardCharsets.UTF_8).length <= limit;
    }
  }
}
