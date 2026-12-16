package fr.uca.dons.search.web;

import fr.uca.dons.search.domain.Notification;
import fr.uca.dons.shared.web.AtomFeeds;
import fr.uca.dons.shared.web.ListingLinks;
import fr.uca.dons.shared.web.Pagination;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.LinkRelation;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

@Component
class NotificationModelAssembler {

  /**
   * The IANA relation `search` names the listing search template, so the saved search has its own.
   */
  private static final LinkRelation SAVED_SEARCH = LinkRelation.of("saved-search");

  private final ListingLinks listingLinks;
  private final AtomFeeds atomFeeds;

  NotificationModelAssembler(ListingLinks listingLinks, AtomFeeds atomFeeds) {
    this.listingLinks = listingLinks;
    this.atomFeeds = atomFeeds;
  }

  EntityModel<NotificationView> toModel(UUID ownerId, Notification notification) {
    String self =
        SearchLinkBuilder.notificationOf(
            ownerId, notification.searchId(), notification.listingId());
    return EntityModel.of(
        new NotificationView(self, notification.listingTitle(), notification.createdAt()),
        Link.of(self),
        listingLinks.toTheListing(notification.listingId(), IanaLinkRelations.RELATED),
        Link.of(SearchLinkBuilder.searchOf(ownerId, notification.searchId()), SAVED_SEARCH));
  }

  NotificationsPageView.Item toPageItem(UUID ownerId, Notification notification) {
    return new NotificationsPageView.Item(
        listingOf(notification),
        notification.listingTitle(),
        notification.createdAt(),
        SearchLinkBuilder.searchOf(ownerId, notification.searchId()));
  }

  NotificationFeedView toFeed(
      UUID ownerId, String self, List<Notification> notifications, Pagination pagination) {
    List<NotificationFeedView.Entry> entries =
        notifications.stream()
            .map(notification ->
                new NotificationFeedView.Entry(
                    SearchLinkBuilder.notificationOf(
                        ownerId, notification.searchId(), notification.listingId()),
                    AtomFeeds.xmlText(notification.listingTitle()),
                    DateTimeFormatter.ISO_INSTANT.format(notification.changedAt()),
                    DateTimeFormatter.ISO_INSTANT.format(notification.createdAt()),
                    listingOf(notification)))
            .toList();
    Instant updated =
        notifications.stream()
            .map(Notification::changedAt)
            .max(Instant::compareTo)
            .orElse(atomFeeds.emptyFeedUpdated());
    return new NotificationFeedView(
        MediaType.APPLICATION_ATOM_XML_VALUE,
        MediaType.TEXT_HTML_VALUE,
        MediaTypes.HAL_JSON_VALUE,
        SearchLinkBuilder.notificationsOf(ownerId, null),
        self,
        DateTimeFormatter.ISO_INSTANT.format(updated),
        pagination.next(),
        pagination.prev(),
        entries);
  }

  private String listingOf(Notification notification) {
    return listingLinks.toTheListing(notification.listingId(), IanaLinkRelations.RELATED).getHref();
  }
}
