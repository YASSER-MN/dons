package fr.uca.dons.social.application;

import fr.uca.dons.listing.application.AvailableListing;
import fr.uca.dons.listing.application.ListingService;
import fr.uca.dons.listing.domain.Listing;
import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.social.domain.Lot;
import fr.uca.dons.social.domain.LotItem;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LotService {

  /** The most listings that a new lot takes, so also the most that its form shows. */
  public static final int MAX_LISTINGS = 50;

  /** The item that the lot now holds, and whether this call added it. */
  public record AddedItem(LotItem item, boolean created) {}

  /** An item of a lot, and whether its reader may remove it. */
  public record FoundItem(LotItem item, boolean removable) {}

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
            chosen.stream().map(LotService::toItem).toList());
    lots.add(lot);
    return lots.find(lot.id()).orElseThrow();
  }

  /**
   * The available listings to choose from for a new lot: those of the donor of the named listing,
   * which comes first, or those of the user when no listing is named.
   */
  @Transactional(readOnly = true)
  public List<AvailableListing> findChoices(CurrentUser user, UUID ownerId, UUID namedId) {
    requireOwner(user, ownerId);
    if (namedId == null) {
      return listings.findAvailable(user.id(), MAX_LISTINGS);
    }
    Listing named = findLive(namedId).orElseThrow(LotRefusal.NotFound::new);
    requireAllowed(named, named.donorId());
    return startingWith(List.of(named), named.donorId());
  }

  /**
   * The named listing and the checked ones come first while they are available. The named one still
   * gives the donor when it was deleted or given meanwhile.
   */
  @Transactional(readOnly = true)
  public List<AvailableListing> findChoicesAgain(
      CurrentUser user, UUID ownerId, UUID namedId, List<UUID> checkedIds) {
    requireOwner(user, ownerId);
    UUID donorId =
        namedId == null
            ? user.id()
            : listings.findDonorOf(namedId).orElseThrow(LotRefusal.NotFound::new);
    List<Listing> first =
        Stream.concat(Stream.ofNullable(namedId), checkedIds.stream())
            .limit(MAX_LISTINGS)
            .flatMap(id -> findLive(id).stream())
            .filter(listing -> refusalOf(listing, donorId).isEmpty())
            .toList();
    return startingWith(first, donorId);
  }

  @Transactional(readOnly = true)
  public Lot find(CurrentUser reader, UUID lotId) {
    return requireReadable(reader, lots.find(lotId));
  }

  @Transactional(readOnly = true)
  public FoundItem findItem(CurrentUser reader, UUID lotId, UUID listingId) {
    Lot lot = requireReadable(reader, lots.find(lotId));
    LotItem item = lot.item(listingId).orElseThrow(LotRefusal.NotFound::new);
    return new FoundItem(item, lot.isCreatedBy(reader.id()));
  }

  @Transactional(readOnly = true)
  public Lot findForTheCreator(CurrentUser user, UUID lotId) {
    return requireCreator(user, lots.find(lotId));
  }

  @Transactional
  public void delete(Lot lot) {
    lots.delete(lot);
  }

  /** An item that its donor gave meanwhile is still an item, so the lot needs no change. */
  @Transactional
  public AddedItem addItem(CurrentUser user, UUID lotId, UUID listingId) {
    Lot lot = requireCreator(user, lots.lock(lotId));
    Optional<LotItem> present = lot.item(listingId);
    if (present.isPresent()) {
      return new AddedItem(present.get(), false);
    }
    Listing listing = findLive(listingId).orElseThrow(LotRefusal.NotFound::new);
    requireAllowed(listing, lot.donorId());
    lots.addItem(lotId, listingId, clock.instant());
    return new AddedItem(toItem(listing), true);
  }

  @Transactional
  public void removeItem(CurrentUser user, UUID lotId, UUID listingId) {
    Lot lot = requireCreator(user, lots.lock(lotId));
    if (lot.item(listingId).isPresent()) {
      lots.removeItem(lotId, listingId);
    }
  }

  @Transactional(readOnly = true)
  public LotPage list(CurrentUser user, UUID ownerId, LotCursor cursor, int size) {
    requireOwner(user, ownerId);
    return lots.list(ownerId, cursor, size);
  }

  private List<AvailableListing> startingWith(List<Listing> first, UUID donorId) {
    return Stream.concat(
            first.stream().map(listing -> new AvailableListing(listing.id(), listing.title())),
            listings.findAvailable(donorId, MAX_LISTINGS).stream())
        .distinct()
        .limit(MAX_LISTINGS)
        .toList();
  }

  private static LotItem toItem(Listing listing) {
    return new LotItem(listing.id(), listing.title(), listing.given());
  }

  private static Lot requireReadable(CurrentUser reader, Optional<Lot> found) {
    return found.filter(lot -> lot.isReadableBy(reader.id())).orElseThrow(LotRefusal.NotFound::new);
  }

  private static Lot requireCreator(CurrentUser user, Optional<Lot> found) {
    Lot lot = requireReadable(user, found);
    if (!lot.isCreatedBy(user.id())) {
      throw new LotRefusal.NotTheCreator();
    }
    return lot;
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
    return Optional.ofNullable(listingId).flatMap(listings::findLive);
  }

  private static void requireAllowed(Listing listing, UUID donorId) {
    refusalOf(listing, donorId)
        .ifPresent(refusal -> {
          throw refusal;
        });
  }

  private static Optional<LotRefusal> refusalOf(Listing listing, UUID donorId) {
    if (listing.given()) {
      return Optional.of(new LotRefusal.GivenListing());
    }
    if (!listing.donorId().equals(donorId)) {
      return Optional.of(new LotRefusal.OtherDonor());
    }
    return Optional.empty();
  }
}
