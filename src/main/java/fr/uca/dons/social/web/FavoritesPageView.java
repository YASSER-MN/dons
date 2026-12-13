package fr.uca.dons.social.web;

import fr.uca.dons.shared.web.Pagination;
import java.time.Instant;
import java.util.List;

/** One page of the favourites page of a user, newest first. Its text form feeds the entity tag. */
record FavoritesPageView(String self, Pagination pagination, List<Item> items) {

  /**
   * One favourite: the title of its listing, the link to the listing page, the date it was added.
   */
  record Item(String title, String listing, Instant addedAt) {}
}
