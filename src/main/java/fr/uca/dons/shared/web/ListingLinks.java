package fr.uca.dons.shared.web;

import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.LinkRelation;

/** The links to the listings. The feature that owns the listings builds them. */
public interface ListingLinks {

  /** The first page of the listings, newest first: the relation `listings`. */
  Link toTheListings();

  /** The templated relation `search`: a client fills in the filters, never a cursor. */
  Link toTheSearch();

  /**
   * The relation `search` filled in with these filters, as any client of it does. A null code and
   * an empty keyword list stay out of the link.
   */
  Link toTheResults(
      String text, String zone, String condition, String delivery, List<String> keywords);

  /** The relations `keywords`, `zones`, `conditions` and `deliveries`, in this order. */
  List<Link> toTheVocabularies();

  /** One listing, with the relation that the linking representation gives it. */
  Link toTheListing(UUID id, LinkRelation relation);

  /** The page with the form that publishes a listing: only an authenticated user can open it. */
  URI ofTheCreateForm();
}
