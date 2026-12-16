package fr.uca.dons.listing.application;

import fr.uca.dons.listing.domain.Listing;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ListingRepository {

  /**
   * Throws {@code OptimisticLockingFailureException} when the stored version is not the one read.
   */
  Listing save(Listing listing);

  /** Finds a deleted listing too: its tombstone answers 410. */
  Optional<Listing> findById(UUID id);

  /** The newest first. */
  List<AvailableListing> findAvailable(UUID donorId, int limit);
}
