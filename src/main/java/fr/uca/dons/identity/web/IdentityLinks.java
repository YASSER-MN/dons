package fr.uca.dons.identity.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import fr.uca.dons.shared.web.AccountLinks;
import fr.uca.dons.shared.web.InputRecordMetadata;
import java.net.URI;
import java.util.UUID;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.mediatype.Affordances;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

@Component
class IdentityLinks implements AccountLinks {

  @Override
  public Link withRegistration(Link entry) {
    return Affordances.of(entry)
        .afford(HttpMethod.POST)
        .withInput(InputRecordMetadata.of(RegistrationInput.class))
        .withInputMediaType(MediaType.APPLICATION_JSON)
        .withTarget(linkTo(methodOn(UserController.class).register(null, null, null)).withSelfRel())
        .withName("register")
        .toLink();
  }

  @Override
  public URI ofTheProfile(UUID userId) {
    return linkTo(methodOn(UserController.class).show(userId, null, null, null, null, null))
        .toUri();
  }

  @Override
  public Link toTheCurrentUser() {
    return linkTo(methodOn(MeController.class).profile(null)).withRel("me");
  }

  @Override
  public URI ofTheLoginPage() {
    return linkTo(methodOn(LoginController.class).form(null, null, null, null)).toUri();
  }

  @Override
  public URI ofTheRegistrationForm() {
    return linkTo(methodOn(UserFormController.class).form(null, null)).toUri();
  }

  @Override
  public URI ofTheLogoutAction() {
    return linkTo(methodOn(LogoutController.class).logout(null, null, null)).toUri();
  }
}
