package fr.uca.dons.listing.web;

import java.util.List;

/**
 * The edit form of a listing: the values of its fields, the codes that each select offers, and the
 * messages of the broken rules in the order of the fields.
 */
record ListingFormView(
    String action,
    String deleteAction,
    long version,
    boolean canEdit,
    String title,
    int titleMaxLength,
    String description,
    int descriptionMaxLength,
    List<Choice> conditions,
    List<Choice> zones,
    List<Choice> deliveries,
    String keywords,
    boolean given,
    boolean hasErrors,
    List<String> errors) {

  /** One option of a select: the page takes the label of the code from the bundle. */
  record Choice(String code, boolean selected) {}
}
