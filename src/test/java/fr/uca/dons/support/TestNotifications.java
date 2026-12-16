package fr.uca.dons.support;

import java.util.List;

/**
 * The notifications of db/testdata, all of dominique, whose searches all have notify off: no
 * publication adds a row to this list.
 */
public final class TestNotifications {

  /** The key of one notification: the ids of its saved search and of its listing. */
  public record Key(String searchId, String listingId) {}

  /**
   * Newest first. The first two share their instant and listing, the last two their instant and
   * search, so each pair is ordered by the other id.
   */
  public static final List<Key> OF_DOMINIQUE =
      List.of(
          new Key(TestSearches.DOMINIQUE_QUIET_SEARCH_ID, TestListings.BICYCLE_ID),
          new Key(TestSearches.DOMINIQUE_SEARCH_ID, TestListings.BICYCLE_ID),
          new Key(TestSearches.DOMINIQUE_QUIET_SEARCH_ID, TestListings.OLD_NEWEST_ID),
          new Key(TestSearches.DOMINIQUE_QUIET_SEARCH_ID, TestListings.OLD_SECOND_ID));

  private TestNotifications() {}
}
