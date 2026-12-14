package fr.uca.dons.listing.web;

import fr.uca.dons.listing.domain.Condition;
import fr.uca.dons.listing.domain.Delivery;
import fr.uca.dons.listing.domain.Zone;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** A code of one list of the domain. The domain enum decides, so the rule lives in one place. */
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = KnownCode.Check.class)
public @interface KnownCode {

  /** Above the longest code of the vocabularies, so that a longer value is refused by size. */
  int MAX_LENGTH = 20;

  CodeList value();

  String message() default "{fr.uca.dons.listing.web.KnownCode.message}";

  Class<?>[] groups() default {};

  Class<? extends Payload>[] payload() default {};

  enum CodeList {
    CONDITION,
    ZONE,
    DELIVERY
  }

  class Check implements ConstraintValidator<KnownCode, String> {

    private CodeList codes;

    @Override
    public void initialize(KnownCode rule) {
      codes = rule.value();
    }

    @Override
    public boolean isValid(String code, ConstraintValidatorContext context) {
      if (code == null) {
        return true;
      }
      try {
        switch (codes) {
          case CONDITION -> Condition.fromCode(code);
          case ZONE -> Zone.fromCode(code);
          case DELIVERY -> Delivery.fromCode(code);
        }
        return true;
      } catch (IllegalArgumentException notACode) {
        return false;
      }
    }
  }
}
