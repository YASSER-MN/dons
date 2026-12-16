package fr.uca.dons.identity.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import fr.uca.dons.identity.domain.User;
import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.FavoriteLinks;
import fr.uca.dons.shared.web.SearchLinks;
import java.util.List;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.stereotype.Component;

@Component
class UserModelAssembler {

  private final FavoriteLinks favoriteLinks;
  private final SearchLinks searchLinks;

  UserModelAssembler(FavoriteLinks favoriteLinks, SearchLinks searchLinks) {
    this.favoriteLinks = favoriteLinks;
    this.searchLinks = searchLinks;
  }

  UserView toView(User user) {
    return toView(user, List.of());
  }

  private static UserView toView(User user, List<String> ownerLinks) {
    String self =
        linkTo(methodOn(UserController.class).show(user.id(), null, null, null, null, null))
            .toUri()
            .toString();
    return new UserView(self, ownerLinks, user.displayName(), user.registeredAt());
  }

  EntityModel<UserView> toModel(User user) {
    return toModel(user, null);
  }

  /**
   * Only the owner can follow the links to the favourites, the searches and the notifications, so
   * only the owner gets them.
   */
  EntityModel<UserView> toModel(User user, CurrentUser viewer) {
    boolean isTheOwner = viewer != null && viewer.id().equals(user.id());
    List<Link> ownerLinks =
        isTheOwner
            ? List.of(
                favoriteLinks.toTheFavorites(user.id()),
                searchLinks.toTheSearches(user.id()),
                searchLinks.toTheNotifications(user.id()))
            : List.of();
    UserView view = toView(user, ownerLinks.stream().map(Link::getHref).toList());
    EntityModel<UserView> model =
        EntityModel.of(view, Link.of(view.self(), IanaLinkRelations.SELF));
    return model.add(ownerLinks);
  }
}
