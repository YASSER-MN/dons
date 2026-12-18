package fr.uca.dons.social.web;

import java.util.List;

record LotCreateFormView(
    String action, String back, List<LotChoice> choices, boolean hasErrors, List<String> errors) {}
