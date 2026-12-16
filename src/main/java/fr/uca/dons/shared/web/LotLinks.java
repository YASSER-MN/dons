package fr.uca.dons.shared.web;

import java.util.UUID;
import org.springframework.hateoas.Link;

/** The links to the lots. The feature that owns the lots builds them. */
public interface LotLinks {

  /** The lots of one user: the relation `lots`. Only that user can follow it. */
  Link toTheLots(UUID userId);

  /** The form that creates a lot of one user, with this listing checked. */
  String toTheCreateForm(UUID userId, UUID listingId);
}
