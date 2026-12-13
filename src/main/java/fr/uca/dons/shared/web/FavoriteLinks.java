package fr.uca.dons.shared.web;

import java.util.UUID;
import org.springframework.hateoas.Link;

/** The links to the favourites. The feature that owns the favourites builds them. */
public interface FavoriteLinks {

  /** The favourites of one user: the relation `favorites`. Only that user can follow it. */
  Link toTheFavorites(UUID userId);

  /**
   * The pair of one user and one listing, whether or not it exists: the relation `favorite`. Only
   * that user can follow it.
   */
  Link toTheFavorite(UUID userId, UUID listingId);

  /** The page that adds the listing to the favourites of the user, or removes it. */
  Link toTheFavoriteForm(UUID userId, UUID listingId);
}
