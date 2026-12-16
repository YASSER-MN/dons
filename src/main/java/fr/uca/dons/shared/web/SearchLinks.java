package fr.uca.dons.shared.web;

import java.util.UUID;
import org.springframework.hateoas.Link;
import org.springframework.util.MultiValueMap;

/** The links to the saved searches. The feature that owns them builds them. */
public interface SearchLinks {

  /** The saved searches of one user: the relation `searches`. Only that user can follow it. */
  Link toTheSearches(UUID userId);

  /** The notifications of one user: the relation `notifications`. Only that user can follow it. */
  Link toTheNotifications(UUID userId);

  /** The form that saves a search of one user, filled from the query of a listing search page. */
  String toTheSaveForm(UUID userId, MultiValueMap<String, String> query);
}
