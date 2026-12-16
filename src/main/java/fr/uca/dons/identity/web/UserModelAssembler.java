package fr.uca.dons.identity.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import fr.uca.dons.identity.domain.User;
import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.ConversationLinks;
import fr.uca.dons.shared.web.FavoriteLinks;
import fr.uca.dons.shared.web.LotLinks;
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
  private final LotLinks lotLinks;
  private final ConversationLinks conversationLinks;

  UserModelAssembler(
      FavoriteLinks favoriteLinks,
      SearchLinks searchLinks,
      LotLinks lotLinks,
      ConversationLinks conversationLinks) {
    this.favoriteLinks = favoriteLinks;
    this.searchLinks = searchLinks;
    this.lotLinks = lotLinks;
    this.conversationLinks = conversationLinks;
  }

  UserView toView(User user, CurrentUser viewer) {
    String self =
        linkTo(methodOn(UserController.class).show(user.id(), null, null, null, null, null))
            .toUri()
            .toString();
    return new UserView(
        self,
        ownerLinks(user, viewer).stream().map(Link::getHref).toList(),
        isTheOwner(user, viewer) ? List.of(lotLinks.toTheLots(user.id()).getHref()) : List.of(),
        isTheOwner(user, viewer)
            ? List.of(conversationLinks.toTheConversations(user.id()).getHref())
            : List.of(),
        user.displayName(),
        user.registeredAt());
  }

  EntityModel<UserView> toModel(User user) {
    return toModel(user, null);
  }

  EntityModel<UserView> toModel(User user, CurrentUser viewer) {
    UserView view = toView(user, viewer);
    EntityModel<UserView> model =
        EntityModel.of(view, Link.of(view.self(), IanaLinkRelations.SELF));
    return model.add(ownerLinks(user, viewer));
  }

  /**
   * Only the owner can follow the links to the favourites, the searches, the notifications, the
   * lots and the conversations, so only the owner gets them.
   */
  private List<Link> ownerLinks(User user, CurrentUser viewer) {
    return isTheOwner(user, viewer)
        ? List.of(
            favoriteLinks.toTheFavorites(user.id()),
            searchLinks.toTheSearches(user.id()),
            searchLinks.toTheNotifications(user.id()),
            lotLinks.toTheLots(user.id()),
            conversationLinks.toTheConversations(user.id()))
        : List.of();
  }

  private static boolean isTheOwner(User user, CurrentUser viewer) {
    return viewer != null && viewer.id().equals(user.id());
  }
}
