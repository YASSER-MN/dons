package fr.uca.dons.social.application;

import fr.uca.dons.social.domain.Lot;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface LotRepository {

  /** The lot with its items in the order in which they were added, without the deleted listings. */
  Optional<Lot> find(UUID lotId);

  /** A page of the lots that the user created or is the donor of. No cursor: the first page. */
  LotPage list(UUID userId, LotCursor cursor, int size);

  /** The ids of the lots that hold the listing and that its donor created, newest first. */
  List<UUID> findOffersOf(UUID listingId, int limit);

  /** Stores the lot and its items, each added at the instant of the lot. */
  void add(Lot lot);

  /**
   * The same lot as {@link #find}, after a lock that keeps the other item writes of this lot out
   * until the transaction ends.
   */
  Optional<Lot> lock(UUID lotId);

  /** Adds a listing that is no item of the lot, and raises the version of the lot. */
  void addItem(UUID lotId, UUID listingId, Instant addedAt);

  /** Removes an item of the lot, and raises the version of the lot. */
  void removeItem(UUID lotId, UUID listingId);

  /**
   * Deletes the lot and its items, not the listings. Refuses with an {@code
   * OptimisticLockingFailureException} when the stored lot has another version.
   */
  void delete(Lot lot);
}
