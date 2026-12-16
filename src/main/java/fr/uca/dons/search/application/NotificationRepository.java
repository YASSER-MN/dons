package fr.uca.dons.search.application;

import fr.uca.dons.listing.domain.Listing;
import fr.uca.dons.search.domain.Notification;
import java.util.Optional;
import java.util.UUID;

public interface NotificationRepository {

  /**
   * One notification for each saved search of another user, with notify on, that the listing
   * matches.
   */
  void insertMatches(Listing listing);

  NotificationPage list(UUID ownerId, NotificationCursor cursor, int size);

  /** A notification of a deleted listing is not found, as it is not listed. */
  Optional<Notification> find(UUID ownerId, UUID searchId, UUID listingId);
}
