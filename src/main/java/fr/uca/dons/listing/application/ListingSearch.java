package fr.uca.dons.listing.application;

import java.util.List;

public interface ListingSearch {

  /** Finds the live listings that match every criterion, at most {@code size} of them. */
  ResultPage find(SearchCriteria criteria, int size);

  /** The distinct keywords of the live listings, in alphabetical order. */
  List<String> keywords();

  boolean isKeywordOfALiveListing(String keyword);
}
