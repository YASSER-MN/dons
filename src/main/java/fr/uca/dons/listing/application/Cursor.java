package fr.uca.dons.listing.application;

import java.util.UUID;

/** The listing at the edge of a page: the next page starts after it, the previous one before. */
public record Cursor(UUID listingId, Direction direction) {

  public enum Direction {
    AFTER,
    BEFORE
  }
}
