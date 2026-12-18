package fr.uca.dons.search.web;

import fr.uca.dons.shared.web.Choice;
import java.util.List;

/** The create form of a saved search: the values of its fields and the codes that each offers. */
record SearchFormView(
    String action,
    String back,
    String text,
    int textMaxLength,
    List<Choice> zones,
    List<Choice> conditions,
    List<Choice> deliveries,
    String keywords,
    boolean notifies,
    boolean hasErrors,
    List<String> errors) {}
