package fr.uca.dons.social.application;

import fr.uca.dons.social.domain.Favorite;
import fr.uca.dons.social.domain.FavoriteChoice;
import java.util.Optional;
import java.util.UUID;

public interface FavoriteRepository {

  /**
   * Stores the pair when its listing exists and is not deleted. Returns false when the pair was
   * already stored or when the listing is missing.
   */
  boolean add(Favorite favorite);

  /** The pair, when it is stored and its listing is not deleted. */
  Optional<Favorite> find(UUID userId, UUID listingId);

  /** The listing when it exists and is not deleted, and whether the pair is stored. */
  Optional<FavoriteChoice> choice(UUID userId, UUID listingId);

  void remove(UUID userId, UUID listingId);

  /**
   * One page of the favourites of the user whose listing is not deleted, newest first, after or
   * before the cursor, or the first page when the cursor is null.
   */
  FavoritePage list(UUID userId, FavoriteCursor cursor, int size);
}
