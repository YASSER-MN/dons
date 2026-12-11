package fr.uca.dons.listing.application;

public interface ListingSearch {

  /** Finds the live listings that match every criterion, at most {@code size} of them. */
  ResultPage find(SearchCriteria criteria, int size);
}
