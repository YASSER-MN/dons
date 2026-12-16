package fr.uca.dons.social.domain;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Listings of one donor, grouped for one transaction. */
public record Lot(
    UUID id, UUID creatorId, UUID donorId, Instant createdAt, long version, List<LotItem> items) {

  public Lot {
    items = List.copyOf(items);
  }

  /** The donor created an offer; any other creator made a request to the donor. */
  public boolean isOffer() {
    return creatorId.equals(donorId);
  }

  public boolean isReadableBy(UUID userId) {
    return isOffer() || isCreatorOrDonor(userId);
  }

  public boolean isCreatorOrDonor(UUID userId) {
    return isCreatedBy(userId) || donorId.equals(userId);
  }

  public boolean isCreatedBy(UUID userId) {
    return creatorId.equals(userId);
  }

  public Optional<LotItem> item(UUID listingId) {
    return items.stream().filter(item -> item.listingId().equals(listingId)).findFirst();
  }
}
