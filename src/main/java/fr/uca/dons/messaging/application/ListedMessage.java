package fr.uca.dons.messaging.application;

import fr.uca.dons.messaging.domain.Message;

/** A message and the name that a page shows of its author. */
public record ListedMessage(Message message, String authorName) {}
