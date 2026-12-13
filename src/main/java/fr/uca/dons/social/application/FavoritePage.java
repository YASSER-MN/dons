package fr.uca.dons.social.application;

import fr.uca.dons.social.domain.ListedFavorite;
import java.util.List;

/** One page of favourites, newest first, and whether favourites follow and precede it. */
public record FavoritePage(List<ListedFavorite> favorites, boolean hasNext, boolean hasPrevious) {

  public FavoritePage {
    favorites = List.copyOf(favorites);
  }
}
