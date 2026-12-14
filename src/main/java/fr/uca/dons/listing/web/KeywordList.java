package fr.uca.dons.listing.web;

import fr.uca.dons.listing.domain.Keywords;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.List;
import java.util.Objects;

/**
 * The keywords of a listing. The domain type decides, so the rule lives in one place; the error is
 * on the whole list, not on one element.
 */
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = KeywordList.Check.class)
public @interface KeywordList {

  String message() default "{fr.uca.dons.listing.web.KeywordList.message}";

  Class<?>[] groups() default {};

  Class<? extends Payload>[] payload() default {};

  class Check implements ConstraintValidator<KeywordList, List<String>> {

    @Override
    public boolean isValid(List<String> slugs, ConstraintValidatorContext context) {
      if (slugs == null) {
        return true;
      }
      if (slugs.stream().anyMatch(Objects::isNull)) {
        return false;
      }
      try {
        new Keywords(slugs);
        return true;
      } catch (IllegalArgumentException notKeywords) {
        return false;
      }
    }
  }
}
