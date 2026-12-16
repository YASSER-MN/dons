package fr.uca.dons.search.application;

import fr.uca.dons.listing.application.NewListingListener;
import fr.uca.dons.listing.domain.Listing;
import fr.uca.dons.search.domain.Notification;
import fr.uca.dons.shared.CurrentUser;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService implements NewListingListener {

  private final NotificationRepository notifications;
  private final SavedSearchService searches;
  private final boolean enabled;

  NotificationService(
      NotificationRepository notifications,
      SavedSearchService searches,
      @Value("${dons.notifications.enabled}") boolean enabled) {
    this.notifications = notifications;
    this.searches = searches;
    this.enabled = enabled;
  }

  /** With the global switch off, no saved search notifies, whatever its own switch says. */
  @Override
  public void published(Listing listing) {
    if (enabled) {
      notifications.insertMatches(listing);
    }
  }

  @Transactional(readOnly = true)
  public NotificationPage list(
      CurrentUser user, UUID ownerId, NotificationCursor cursor, int size) {
    searches.requireOwner(user, ownerId);
    return notifications.list(ownerId, cursor, size);
  }

  @Transactional(readOnly = true)
  public Notification find(CurrentUser user, UUID ownerId, UUID searchId, UUID listingId) {
    searches.requireOwner(user, ownerId);
    return notifications.find(ownerId, searchId, listingId).orElseThrow(NotOwnedOrUnknown::new);
  }
}
