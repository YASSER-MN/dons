package fr.uca.dons.identity.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import fr.uca.dons.identity.domain.User;
import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.FavoriteLinks;
import java.util.List;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.stereotype.Component;

@Component
class UserModelAssembler {

  private final FavoriteLinks favoriteLinks;

  UserModelAssembler(FavoriteLinks favoriteLinks) {
    this.favoriteLinks = favoriteLinks;
  }

  UserView toView(User user) {
    return toView(user, List.of());
  }

  private static UserView toView(User user, List<String> favorites) {
    String self =
        linkTo(methodOn(UserController.class).show(user.id(), null, null, null, null, null))
            .toUri()
            .toString();
    return new UserView(self, favorites, user.displayName(), user.registeredAt());
  }

  EntityModel<UserView> toModel(User user) {
    return toModel(user, null);
  }

  /** Only the owner can follow the link to the favourites, so only the owner gets it. */
  EntityModel<UserView> toModel(User user, CurrentUser viewer) {
    boolean isTheOwner = viewer != null && viewer.id().equals(user.id());
    List<Link> favorites =
        isTheOwner ? List.of(favoriteLinks.toTheFavorites(user.id())) : List.of();
    UserView view = toView(user, favorites.stream().map(Link::getHref).toList());
    EntityModel<UserView> model =
        EntityModel.of(view, Link.of(view.self(), IanaLinkRelations.SELF));
    return model.add(favorites);
  }
}
