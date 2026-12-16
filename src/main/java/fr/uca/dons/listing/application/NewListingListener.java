package fr.uca.dons.listing.application;

import fr.uca.dons.listing.domain.Listing;

/**
 * Hears of each new listing inside the transaction of its publication, so that what it writes
 * commits or rolls back with the listing.
 */
public interface NewListingListener {

  void published(Listing listing);
}
