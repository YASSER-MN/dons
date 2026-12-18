package fr.uca.dons.search.web;

import java.util.List;

/**
 * The edit form of a saved search: its fixed filters, the notify box, the version that the form
 * shows and the delete form.
 */
record SearchEditFormView(
    String action,
    String back,
    String deleteAction,
    Long version,
    SearchesPageView.Item search,
    boolean notifies,
    boolean hasErrors,
    List<String> errors) {}
