package fr.uca.dons.listing.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * A listing of an object to give. The version is null until the listing is stored for the first
 * time; {@code deletedAt} is set once the donor deletes it.
 */
public record Listing(
    UUID id,
    UUID donorId,
    String title,
    String description,
    Condition condition,
    Zone zone,
    Delivery delivery,
    Keywords keywords,
    Instant publishedAt,
    Instant updatedAt,
    boolean given,
    Instant deletedAt,
    Long version) {

  /** The donor and the publication date stay: a client cannot change them (S-09). */
  public Listing edit(ListingChanges changes, Instant now) {
    if (given) {
      throw new ListingGiven();
    }
    return new Listing(
        id,
        donorId,
        changes.title(),
        changes.description(),
        changes.condition(),
        changes.zone(),
        changes.delivery(),
        changes.keywords(),
        publishedAt,
        now,
        changes.given(),
        deletedAt,
        version);
  }

  /** A deleted listing keeps its values: its URL answers 410 from then on. */
  public Listing delete(Instant now) {
    return new Listing(
        id,
        donorId,
        title,
        description,
        condition,
        zone,
        delivery,
        keywords,
        publishedAt,
        updatedAt,
        given,
        now,
        version);
  }
}
