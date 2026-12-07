package fr.uca.dons.support;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Names the requirements of docs/spec/requirements.md that a test proves. A value on a class
 * applies to each test of the class, inherited tests included.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.METHOD, ElementType.TYPE})
public @interface Req {
  String[] value();
}
