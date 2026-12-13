package fr.uca.dons.social.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;

import fr.uca.dons.shared.web.FavoriteLinks;
import java.util.UUID;
import org.springframework.hateoas.Link;
import org.springframework.stereotype.Component;

@Component
class SocialLinks implements FavoriteLinks {

  @Override
  public Link toTheFavorites(UUID userId) {
    return linkTo(FavoritesController.class, userId).withRel("favorites");
  }

  @Override
  public Link toTheFavorite(UUID userId, UUID listingId) {
    return Link.of(favoriteOf(userId, listingId), "favorite");
  }

  static String favoriteOf(UUID userId, UUID listingId) {
    return linkTo(FavoriteController.class, userId).slash(listingId).toUri().toString();
  }
}
