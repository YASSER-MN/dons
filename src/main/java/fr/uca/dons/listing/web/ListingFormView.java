package fr.uca.dons.listing.web;

import fr.uca.dons.shared.web.Choice;
import java.util.List;

/**
 * The edit form of a listing: the values of its fields, the codes that each select offers, and the
 * messages of the broken rules in the order of the fields.
 */
record ListingFormView(
    String action,
    String back,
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
    List<String> errors) {}
