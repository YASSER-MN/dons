package fr.uca.dons.listing.application;

import fr.uca.dons.listing.domain.Listing;
import fr.uca.dons.listing.domain.ListingChanges;
import fr.uca.dons.listing.domain.ListingDeleted;
import fr.uca.dons.listing.domain.ListingGiven;
import fr.uca.dons.listing.domain.ListingNotFound;
import fr.uca.dons.listing.domain.NotTheDonor;
import fr.uca.dons.shared.CurrentUser;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ListingService {

  private final ListingRepository listings;
  private final Clock clock;

  ListingService(ListingRepository listings, Clock clock) {
    this.listings = listings;
    this.clock = clock;
  }

  /**
   * Saves with the version of the listing that was read: a later write in between makes it fail.
   */
  @Transactional
  public Listing edit(Listing current, ListingChanges changes) {
    return listings.save(current.edit(changes, clock.instant()));
  }

  /** Saves with the version of the listing that was read, as {@link #edit} does. */
  @Transactional
  public void delete(Listing current) {
    listings.save(current.delete(clock.instant()));
  }

  @Transactional(readOnly = true)
  public Listing find(UUID id) {
    Listing listing = listings.findById(id).orElseThrow(ListingNotFound::new);
    if (listing.deletedAt() != null) {
      throw new ListingDeleted();
    }
    return listing;
  }

  /** A given listing is final: only a delete is left (F-13). */
  @Transactional(readOnly = true)
  public Listing findForEdit(UUID id, CurrentUser user) {
    Listing listing = findForTheDonor(id, user);
    if (listing.given()) {
      throw new ListingGiven();
    }
    return listing;
  }

  /** Only the donor changes a listing (S-05). */
  @Transactional(readOnly = true)
  public Listing findForTheDonor(UUID id, CurrentUser user) {
    Listing listing = find(id);
    if (!listing.donorId().equals(user.id())) {
      throw new NotTheDonor();
    }
    return listing;
  }
}
