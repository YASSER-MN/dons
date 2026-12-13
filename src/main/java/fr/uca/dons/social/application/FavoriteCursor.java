package fr.uca.dons.social.application;

import fr.uca.dons.shared.PageDirection;
import java.time.Instant;
import java.util.UUID;

/**
 * The edge of a page of favourites. It carries the keyset values of the edge favourite, so it stays
 * a position after that favourite is removed.
 */
public record FavoriteCursor(Instant addedAt, UUID listingId, PageDirection direction) {}
