package fr.uca.dons.social.web;

import jakarta.validation.constraints.Size;

/** The fields of the favourite form: no action adds the listing, the action `delete` removes it. */
record FavoriteFormInput(@Size(max = FavoriteFormInput.ACTION_MAX_LENGTH) String action) {

  static final String DELETE_ACTION = "delete";

  /** The length of the only accepted action; any other value is refused with 400. */
  static final int ACTION_MAX_LENGTH = 6;
}
