package fr.uca.dons.messaging.web;

import java.util.UUID;

/**
 * The id is only a proposal: a second post of the same form finds the first message by it. The text
 * of the form binds to {@link MessageInput}, which holds its rules.
 */
record MessageFormInput(UUID messageId) {}
