package fr.uca.dons.social.web;

import java.util.List;

record LotEditFormView(
    String action,
    String back,
    long version,
    String addAction,
    String removeAction,
    String deleteAction,
    List<LotEditFormItem> items,
    List<LotChoice> choices,
    boolean hasErrors,
    List<String> errors) {}
