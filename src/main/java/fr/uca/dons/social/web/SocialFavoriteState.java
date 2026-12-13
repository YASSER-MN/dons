package fr.uca.dons.social.web;

import fr.uca.dons.shared.web.FavoriteState;
import fr.uca.dons.social.application.FavoriteService;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
class SocialFavoriteState implements FavoriteState {

  private final FavoriteService favorites;

  SocialFavoriteState(FavoriteService favorites) {
    this.favorites = favorites;
  }

  @Override
  public boolean isFavorite(UUID userId, UUID listingId) {
    return favorites.isFavorite(userId, listingId);
  }
}
