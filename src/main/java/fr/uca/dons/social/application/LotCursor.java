package fr.uca.dons.social.application;

import fr.uca.dons.shared.PageDirection;
import java.time.Instant;
import java.util.UUID;

/**
 * The edge of a page of lots. It carries the keyset values of the edge lot, so it stays a position
 * after that lot is deleted.
 */
public record LotCursor(Instant createdAt, UUID id, PageDirection direction) {}
