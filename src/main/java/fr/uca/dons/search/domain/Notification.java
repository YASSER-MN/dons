package fr.uca.dons.search.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * A new listing that matched a saved search when it was published. The pair of ids is its key; the
 * instant is the publication of the listing.
 */
public record Notification(
    UUID searchId,
    UUID listingId,
    String listingTitle,
    Instant createdAt,
    Instant listingUpdatedAt) {

  /** The notification shows the current title of its listing, so it changes with the listing. */
  public Instant changedAt() {
    return listingUpdatedAt.isAfter(createdAt) ? listingUpdatedAt : createdAt;
  }
}
