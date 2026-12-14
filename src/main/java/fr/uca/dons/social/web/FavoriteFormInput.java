package fr.uca.dons.social.web;

import fr.uca.dons.shared.web.FormActions;
import jakarta.validation.constraints.Size;

/** The fields of the favourite form: no action adds the listing, the action `delete` removes it. */
record FavoriteFormInput(@Size(max = FormActions.ACTION_MAX_LENGTH) String action) {}
