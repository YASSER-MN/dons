package fr.uca.dons.messaging.application;

import java.util.UUID;

/**
 * What a user sees of a subject before the first message. The listing title is null when the
 * subject is a lot.
 */
public record ConversationStart(UUID donorId, String listingTitle) {}
