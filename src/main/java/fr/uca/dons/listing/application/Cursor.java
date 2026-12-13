package fr.uca.dons.listing.application;

import fr.uca.dons.shared.PageDirection;
import java.util.UUID;

/** The listing at the edge of a page: the next page starts after it, the previous one before. */
public record Cursor(UUID listingId, PageDirection direction) {}
