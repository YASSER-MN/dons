package fr.uca.dons.search.web;

import fr.uca.dons.shared.web.Pagination;
import java.time.Instant;
import java.util.List;

/** One page of the notifications page of a user, newest first. Its text form feeds the tag. */
record NotificationsPageView(String self, Pagination pagination, List<Item> items) {

  /** One notification: its listing, the instant of the publication, and its saved search. */
  record Item(String listing, String listingTitle, Instant createdAt, String search) {}
}
