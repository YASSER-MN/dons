package fr.uca.dons.identity.web;

import java.util.List;

record RegistrationFormView(
    String action, String username, String displayName, boolean hasErrors, List<String> errors) {}
