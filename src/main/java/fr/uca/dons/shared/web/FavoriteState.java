package fr.uca.dons.shared.web;

import java.util.UUID;

/** Whether a user keeps a listing. The feature that owns the favourites answers. */
public interface FavoriteState {

  boolean isFavorite(UUID userId, UUID listingId);
}
