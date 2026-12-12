package fr.uca.dons.shared.web;

import java.util.List;
import org.springframework.hateoas.Link;

/** The links to the listing collection. The feature that owns the listings builds them. */
public interface ListingLinks {

  /** The first page of the listings, newest first: the relation `listings`. */
  Link toTheListings();

  /** The templated relation `search`: a client fills in the filters, never a cursor. */
  Link toTheSearch();

  /** The relations `keywords`, `zones`, `conditions` and `deliveries`, in this order. */
  List<Link> toTheVocabularies();
}
