package fr.uca.dons.social.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import fr.uca.dons.shared.web.FavoriteLinks;
import java.util.UUID;
import org.springframework.hateoas.Link;
import org.springframework.stereotype.Component;

@Component
class SocialLinks implements FavoriteLinks {

  @Override
  public Link toTheFavorites(UUID userId) {
    return Link.of(favoritesOf(userId), "favorites");
  }

  @Override
  public Link toTheFavorite(UUID userId, UUID listingId) {
    return Link.of(favoriteOf(userId, listingId), "favorite");
  }

  @Override
  public Link toTheFavoriteForm(UUID userId, UUID listingId) {
    return Link.of(favoriteFormOf(userId, listingId));
  }

  static String favoritesOf(UUID userId) {
    return linkTo(FavoritesController.class, userId).toUri().toString();
  }

  static String favoriteFormOf(UUID userId, UUID listingId) {
    return linkTo(methodOn(FavoriteFormController.class).form(userId, listingId, null, null, null))
        .toUri()
        .toString();
  }

  static String favoriteOf(UUID userId, UUID listingId) {
    return linkTo(FavoriteController.class, userId).slash(listingId).toUri().toString();
  }
}
