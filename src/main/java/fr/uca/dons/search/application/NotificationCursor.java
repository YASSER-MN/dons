package fr.uca.dons.search.application;

import fr.uca.dons.shared.PageDirection;
import java.time.Instant;
import java.util.UUID;

/**
 * The edge of a page of notifications. It carries the keyset values of the edge notification, so it
 * stays a position after that notification is gone.
 */
public record NotificationCursor(
    Instant createdAt, UUID listingId, UUID searchId, PageDirection direction) {}
