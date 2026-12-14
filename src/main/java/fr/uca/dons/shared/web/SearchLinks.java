package fr.uca.dons.shared.web;

import java.util.UUID;
import org.springframework.hateoas.Link;

/** The links to the saved searches. The feature that owns them builds them. */
public interface SearchLinks {

  /** The saved searches of one user: the relation `searches`. Only that user can follow it. */
  Link toTheSearches(UUID userId);
}
