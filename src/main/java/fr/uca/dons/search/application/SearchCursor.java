package fr.uca.dons.search.application;

import fr.uca.dons.shared.PageDirection;
import java.time.Instant;
import java.util.UUID;

/**
 * The edge of a page of saved searches. It carries the keyset values of the edge search, so it
 * stays a position after that search is deleted.
 */
public record SearchCursor(Instant createdAt, UUID id, PageDirection direction) {}
