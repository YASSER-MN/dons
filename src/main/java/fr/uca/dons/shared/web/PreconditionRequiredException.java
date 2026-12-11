package fr.uca.dons.shared.web;

import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;

/** A write sent no precondition that can protect it from a lost update: RFC 6585, section 3. */
public final class PreconditionRequiredException extends ErrorResponseException {

  public PreconditionRequiredException() {
    super(HttpStatus.PRECONDITION_REQUIRED);
  }
}
