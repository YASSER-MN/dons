package fr.uca.dons.social.web;

import fr.uca.dons.shared.web.ListingLinks;
import fr.uca.dons.social.domain.Favorite;
import fr.uca.dons.social.domain.ListedFavorite;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.mediatype.Affordances;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;

@Component
class FavoriteModelAssembler {

  private final ListingLinks listingLinks;

  FavoriteModelAssembler(ListingLinks listingLinks) {
    this.listingLinks = listingLinks;
  }

  EntityModel<FavoriteView> toModel(Favorite favorite) {
    String self = self(favorite);
    return EntityModel.of(
        new FavoriteView(self, favorite.addedAt()),
        Affordances.of(Link.of(self)).afford(HttpMethod.DELETE).toLink(),
        Link.of(SocialLinks.favoritesOf(favorite.userId()), IanaLinkRelations.COLLECTION),
        listingLinks.toTheListing(favorite.listingId(), IanaLinkRelations.RELATED));
  }

  EntityModel<ListedFavoriteView> toModel(ListedFavorite listed) {
    Favorite favorite = listed.favorite();
    String self = self(favorite);
    return EntityModel.of(
        new ListedFavoriteView(self, listed.title(), favorite.addedAt()),
        Link.of(self),
        listingLinks.toTheListing(favorite.listingId(), IanaLinkRelations.RELATED));
  }

  FavoritesPageView.Item toPageItem(ListedFavorite listed) {
    Favorite favorite = listed.favorite();
    return new FavoritesPageView.Item(
        listed.title(),
        listingLinks.toTheListing(favorite.listingId(), IanaLinkRelations.RELATED).getHref(),
        favorite.addedAt());
  }

  private static String self(Favorite favorite) {
    return SocialLinks.favoriteOf(favorite.userId(), favorite.listingId());
  }
}
