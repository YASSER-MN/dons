package fr.uca.dons.messaging.web;

import java.util.List;

record MessageFormView(
    String action,
    String conversation,
    String recipientName,
    String text,
    int textMaxLength,
    boolean hasErrors,
    List<String> errors) {}
