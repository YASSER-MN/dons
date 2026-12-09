package fr.uca.dons.identity.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import fr.uca.dons.identity.domain.User;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.server.RepresentationModelAssembler;
import org.springframework.stereotype.Component;

@Component
class UserModelAssembler implements RepresentationModelAssembler<User, EntityModel<UserView>> {

  UserView toView(User user) {
    String self =
        linkTo(methodOn(UserApiController.class).show(user.id(), null, null, null, null))
            .toUri()
            .toString();
    return new UserView(self, user.displayName(), user.registeredAt());
  }

  @Override
  public EntityModel<UserView> toModel(User user) {
    UserView view = toView(user);
    return EntityModel.of(view, Link.of(view.self(), IanaLinkRelations.SELF));
  }
}
