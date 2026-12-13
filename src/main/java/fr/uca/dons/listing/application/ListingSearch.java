package fr.uca.dons.listing.application;

public interface ListingSearch {

  /** Finds the live listings that match every criterion, at most {@code size} of them. */
  ResultPage find(SearchCriteria criteria, int size);

  /**
   * The distinct keywords of the live listings, in alphabetical order, at most {@code size} of
   * them, from the first one or from the cursor when it is given.
   */
  KeywordPage keywords(KeywordCursor cursor, int size);

  boolean isKeywordOfALiveListing(String keyword);
}
