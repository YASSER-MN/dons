package fr.uca.dons.social.web;

import java.time.Instant;
import java.util.List;

/** The favourites page of a user, newest first. Its text form feeds the entity tag. */
record FavoritesPageView(String self, List<Item> items) {

  /**
   * One favourite: the title of its listing, the link to the listing page, the date it was added.
   */
  record Item(String title, String listing, Instant addedAt) {}
}
