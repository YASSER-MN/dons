package fr.uca.dons.social.application;

import fr.uca.dons.listing.application.ListingService;
import fr.uca.dons.listing.domain.Listing;
import fr.uca.dons.listing.domain.ListingDeleted;
import fr.uca.dons.listing.domain.ListingNotFound;
import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.social.domain.Lot;
import fr.uca.dons.social.domain.LotItem;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LotService {

  private final LotRepository lots;
  private final ListingService listings;
  private final Clock clock;

  LotService(LotRepository lots, ListingService listings, Clock clock) {
    this.lots = lots;
    this.listings = listings;
    this.clock = clock;
  }

  /** The lot is read back: the database orders its items and rounds its instant. */
  @Transactional
  public Lot create(CurrentUser creator, UUID ownerId, List<UUID> listingIds) {
    requireOwner(creator, ownerId);
    List<Listing> chosen = findEach(listingIds).stream().distinct().toList();
    UUID donorId = chosen.getFirst().donorId();
    chosen.forEach(listing -> requireAllowed(listing, donorId));
    Lot lot =
        new Lot(
            UUID.randomUUID(),
            creator.id(),
            donorId,
            clock.instant(),
            0,
            chosen.stream()
                .map(listing -> new LotItem(listing.id(), listing.title(), listing.given()))
                .toList());
    lots.add(lot);
    return lots.find(lot.id()).orElseThrow();
  }

  @Transactional(readOnly = true)
  public Lot find(CurrentUser reader, UUID lotId) {
    return lots.find(lotId)
        .filter(lot -> lot.isReadableBy(reader.id()))
        .orElseThrow(LotRefusal.NotFound::new);
  }

  @Transactional(readOnly = true)
  public LotPage list(CurrentUser user, UUID ownerId, LotCursor cursor, int size) {
    requireOwner(user, ownerId);
    return lots.list(ownerId, cursor, size);
  }

  private static void requireOwner(CurrentUser user, UUID ownerId) {
    if (!ownerId.equals(user.id())) {
      throw new LotRefusal.NotFound();
    }
  }

  private List<Listing> findEach(List<UUID> listingIds) {
    List<Optional<Listing>> found = listingIds.stream().map(this::findLive).toList();
    List<Integer> unknown =
        IntStream.range(0, found.size())
            .filter(position -> found.get(position).isEmpty())
            .boxed()
            .toList();
    if (!unknown.isEmpty()) {
      throw new UnknownListings(unknown);
    }
    return found.stream().flatMap(Optional::stream).toList();
  }

  private Optional<Listing> findLive(UUID listingId) {
    if (listingId == null) {
      return Optional.empty();
    }
    try {
      return Optional.of(listings.find(listingId));
    } catch (ListingNotFound | ListingDeleted absent) {
      return Optional.empty();
    }
  }

  private static void requireAllowed(Listing listing, UUID donorId) {
    if (listing.given()) {
      throw new LotRefusal.GivenListing();
    }
    if (!listing.donorId().equals(donorId)) {
      throw new LotRefusal.OtherDonor();
    }
  }
}
