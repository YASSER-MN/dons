package fr.uca.dons.listing.application;

import fr.uca.dons.listing.domain.Listing;
import java.util.List;

/** The listings of one page, newest first, and whether a page exists on each side. */
public record ResultPage(List<Listing> listings, boolean hasNext, boolean hasPrevious) {

  public ResultPage {
    listings = List.copyOf(listings);
  }
}
