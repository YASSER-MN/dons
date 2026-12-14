package fr.uca.dons.search.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * The filters that a user keeps, and whether new listings that match them notify the user. The
 * switch is {@code notifies}: a record component cannot be named {@code notify}, the final method
 * of {@code Object}.
 */
public record SavedSearch(
    UUID id, UUID ownerId, Filters filters, boolean notifies, Instant createdAt, Long version) {

  public SavedSearch withNotifies(boolean notifies) {
    return new SavedSearch(id, ownerId, filters, notifies, createdAt, version);
  }
}
