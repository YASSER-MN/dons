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

  /**
   * The most listings that one creation or one addition takes, so also the most that a form offers.
   * It does not bound the items of a lot.
   */
  public static final int MAX_CHOSEN_LISTINGS = 50;

  private static final int MAX_OFFERS = 10;

  /** The item that the lot now holds, and whether this call added it. */
  public record AddedItem(LotItem item, boolean created) {}

  /** An item of a lot, and whether its reader may remove it. */
  public record FoundItem(LotItem item, boolean removable) {}

  /** A lot and the available listings of its donor that it does not hold. */
  public record EditableLot(Lot lot, List<AvailableListing> available) {}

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
      return listings.findAvailable(user.id(), MAX_CHOSEN_LISTINGS);
    }
    Listing named = findLive(namedId).orElseThrow(LotRefusal.NotFound::new);
    requireAllowed(named, named.donorId());
    return startingWith(List.of(named), named.donorId(), MAX_CHOSEN_LISTINGS);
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
        findAllowed(Stream.concat(Stream.ofNullable(namedId), checkedIds.stream()), donorId);
    return startingWith(first, donorId, MAX_CHOSEN_LISTINGS);
  }

  @Transactional(readOnly = true)
  public Lot find(CurrentUser reader, UUID lotId) {
    return requireReadable(reader, lots.find(lotId));
  }

  /**
   * The lot, when the reader can read it. A caller with its own transaction needs this: an
   * exception of {@link #find} marks the transaction that they share for rollback.
   */
  @Transactional(readOnly = true)
  public Optional<Lot> findReadable(CurrentUser reader, UUID lotId) {
    return readable(reader, lots.find(lotId));
  }

  /**
   * The lot, when the reader can read it. No other transaction changes or deletes it before the
   * transaction of the caller ends.
   */
  @Transactional
  public Optional<Lot> lockReadable(CurrentUser reader, UUID lotId) {
    return readable(reader, lots.lock(lotId));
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

  /** The checked listings come first while the lot can still take them. */
  @Transactional(readOnly = true)
  public EditableLot findToEdit(CurrentUser user, UUID lotId, List<UUID> checkedIds) {
    Lot lot = requireCreator(user, lots.find(lotId));
    List<Listing> first = findAllowed(checkedIds.stream(), lot.donorId());
    // The items are among the available listings of the donor: without the larger limit, they
    // would take the places of listings that the lot can still take.
    List<AvailableListing> available =
        startingWith(first, lot.donorId(), MAX_CHOSEN_LISTINGS + lot.items().size()).stream()
            .filter(listing -> lot.item(listing.id()).isEmpty())
            .limit(MAX_CHOSEN_LISTINGS)
            .toList();
    return new EditableLot(lot, available);
  }

  /** Gives false, and deletes nothing, when the lot changed after the version was read. */
  @Transactional
  public boolean deleteIfCurrent(CurrentUser user, UUID lotId, long version) {
    Lot lot = requireCreator(user, lots.lock(lotId));
    if (lot.version() != version) {
      return false;
    }
    lots.delete(lot);
    return true;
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

  /** Adds all the listings or, when one of them is refused, none. */
  @Transactional
  public void addItems(CurrentUser user, UUID lotId, List<UUID> listingIds) {
    Lot lot = requireCreator(user, lots.lock(lotId));
    List<Listing> added = findEach(listingIds.stream().distinct().toList());
    added.stream()
        .filter(listing -> lot.item(listing.id()).isEmpty())
        .forEach(listing -> {
          requireAllowed(listing, lot.donorId());
          lots.addItem(lotId, listing.id(), clock.instant());
        });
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

  /** The newest offers that hold the listing. Each authenticated user can read them. */
  @Transactional(readOnly = true)
  public List<UUID> findOffersOf(UUID listingId) {
    return lots.findOffersOf(listingId, MAX_OFFERS);
  }

  private List<Listing> findAllowed(Stream<UUID> listingIds, UUID donorId) {
    return listingIds
        .limit(MAX_CHOSEN_LISTINGS)
        .flatMap(id -> findLive(id).stream())
        .filter(listing -> refusalOf(listing, donorId).isEmpty())
        .toList();
  }

  private List<AvailableListing> startingWith(List<Listing> first, UUID donorId, int limit) {
    return Stream.concat(
            first.stream().map(listing -> new AvailableListing(listing.id(), listing.title())),
            listings.findAvailable(donorId, limit).stream())
        .distinct()
        .limit(limit)
        .toList();
  }

  private static LotItem toItem(Listing listing) {
    return new LotItem(listing.id(), listing.title(), listing.given());
  }

  private static Lot requireReadable(CurrentUser reader, Optional<Lot> found) {
    return readable(reader, found).orElseThrow(LotRefusal.NotFound::new);
  }

  private static Optional<Lot> readable(CurrentUser reader, Optional<Lot> found) {
    return found.filter(lot -> lot.isReadableBy(reader.id()));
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
