package fr.uca.dons.search.web;

import fr.uca.dons.shared.web.FormActions;
import jakarta.validation.constraints.Size;

/**
 * The fields of the edit form of a saved search: no action changes the notify switch, the action
 * `delete` removes the search. A browser sends no field for an unchecked box, so an absent box
 * turns the notifications off.
 */
record SearchEditFormInput(
    Long version, Boolean notifies, @Size(max = FormActions.ACTION_MAX_LENGTH) String action) {

  boolean notifiesOn() {
    return Boolean.TRUE.equals(notifies);
  }
}
