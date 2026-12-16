package fr.uca.dons.messaging.application;

import fr.uca.dons.shared.PageDirection;
import java.time.Instant;
import java.util.UUID;

/**
 * The edge of a page of conversations. It carries the keyset values of the edge, so it stays a
 * position after a new message moves that conversation to the first page.
 */
public record ConversationCursor(Instant lastMessageAt, UUID id, PageDirection direction) {}
