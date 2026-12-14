package fr.uca.dons.shared.web;

import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;

/** The values of the hidden field `action` of a browser form. */
public final class FormActions {

  /** The form removes the resource instead of changing it. */
  public static final String DELETE = "delete";

  /** The length of the longest accepted action; a longer value is refused with 400. */
  public static final int ACTION_MAX_LENGTH = 6;

  private FormActions() {}

  /** The change form posts no action and the delete form posts the only action that exists. */
  public static void requireKnown(String action) {
    if (action != null && !DELETE.equals(action)) {
      throw new ErrorResponseException(HttpStatus.BAD_REQUEST);
    }
  }
}
