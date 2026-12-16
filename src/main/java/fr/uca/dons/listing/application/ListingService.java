package fr.uca.dons.listing.application;

import fr.uca.dons.listing.domain.Listing;
import fr.uca.dons.listing.domain.ListingChanges;
import fr.uca.dons.listing.domain.ListingDeleted;
import fr.uca.dons.listing.domain.ListingGiven;
import fr.uca.dons.listing.domain.ListingNotFound;
import fr.uca.dons.listing.domain.NotTheDonor;
import fr.uca.dons.listing.domain.Publication;
import fr.uca.dons.shared.CurrentUser;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ListingService {

  private final ListingRepository listings;
  private final ListingSearch search;
  private final NewListingListener listener;
  private final Clock clock;

  ListingService(
      ListingRepository listings, ListingSearch search, NewListingListener listener, Clock clock) {
    this.listings = listings;
    this.search = search;
    this.listener = listener;
    this.clock = clock;
  }

  /**
   * Empty when the cursor names no listing. A deleted listing still names a cursor: a link to the
   * page after it stays valid.
   */
  @Transactional(readOnly = true)
  public Optional<ResultPage> search(SearchCriteria criteria, int size) {
    if (criteria.cursor() != null && listings.findById(criteria.cursor().listingId()).isEmpty()) {
      return Optional.empty();
    }
    return Optional.of(search.find(criteria, size));
  }

  @Transactional(readOnly = true)
  public KeywordPage keywords(KeywordCursor cursor, int size) {
    return search.keywords(cursor, size);
  }

  @Transactional(readOnly = true)
  public boolean isKeywordOfALiveListing(String keyword) {
    return search.isKeywordOfALiveListing(keyword);
  }

  /** The donor and the dates come from the server, never from the client (S-09). */
  @Transactional
  public Listing publish(CurrentUser donor, Publication publication) {
    Instant now = clock.instant();
    Listing listing =
        listings.save(
            new Listing(
                UUID.randomUUID(),
                donor.id(),
                publication.title(),
                publication.description(),
                publication.condition(),
                publication.zone(),
                publication.delivery(),
                publication.keywords(),
                now,
                now,
                false,
                null,
                null));
    listener.published(listing);
    return listing;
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

  /**
   * Empty when the id names no listing or a deleted one. A caller that goes on without the listing
   * needs this: an exception of {@link #find} marks the transaction that they share for rollback.
   */
  @Transactional(readOnly = true)
  public Optional<Listing> findLive(UUID id) {
    return listings.findById(id).filter(listing -> listing.deletedAt() == null);
  }

  /** Empty when the id names no listing. A deleted listing keeps its donor. */
  @Transactional(readOnly = true)
  public Optional<UUID> findDonorOf(UUID id) {
    return listings.findById(id).map(Listing::donorId);
  }

  @Transactional(readOnly = true)
  public List<AvailableListing> findAvailable(UUID donorId, int limit) {
    return listings.findAvailable(donorId, limit);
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
