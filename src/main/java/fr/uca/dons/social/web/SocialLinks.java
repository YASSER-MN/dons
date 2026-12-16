package fr.uca.dons.social.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import fr.uca.dons.shared.web.FavoriteLinks;
import fr.uca.dons.shared.web.PageLinks;
import fr.uca.dons.social.application.FavoriteCursor;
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
    return favoritesOf(userId, null);
  }

  /**
   * The HTML handler shares the path of the HAL one and, unlike it, declares no checked exception.
   */
  static String favoritesOf(UUID userId, FavoriteCursor cursor) {
    return PageLinks.addressOf(
        cursor,
        FavoriteCursor::direction,
        FavoriteCursorToken::write,
        (after, before) ->
            linkTo(
                    methodOn(FavoritesController.class)
                        .page(userId, after, before, null, null, null, null))
                .toUri()
                .toString());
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
