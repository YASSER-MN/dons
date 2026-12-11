package fr.uca.dons.shared.web;

import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;

/** A precondition of the request is false for the current state: RFC 9110, section 15.5.13. */
public final class PreconditionFailedException extends ErrorResponseException {

  public PreconditionFailedException() {
    super(HttpStatus.PRECONDITION_FAILED);
  }
}
