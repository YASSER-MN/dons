package fr.uca.dons.shared.web;

import java.util.List;
import java.util.UUID;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.LinkRelation;

/** The links to the lots. The feature that owns the lots builds them. */
public interface LotLinks {

  /** From a listing to each offer that holds it. */
  LinkRelation LOT = LinkRelation.of("lot");

  /** The lots of one user: the relation `lots`. Only that user can follow it. */
  Link toTheLots(UUID userId);

  Link toTheLot(UUID lotId, LinkRelation relation);

  /** The form that creates a lot of one user, with this listing checked. */
  String toTheCreateForm(UUID userId, UUID listingId);

  /** The newest lots that the donor of the listing offers and that hold it, newest first. */
  List<String> toTheOffersOf(UUID listingId);
}
