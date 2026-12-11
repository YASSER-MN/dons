package fr.uca.dons.shared.web;

import java.net.URI;
import java.util.UUID;
import org.springframework.hateoas.Link;

/** The links to the account resources. The feature that owns the accounts builds them. */
public interface AccountLinks {

  URI ofTheProfile(UUID userId);

  Link withRegistration(Link entry);

  /**
   * The link to the profile of whoever sends the request. Only an authenticated user follows it.
   */
  Link toTheCurrentUser();

  URI ofTheLoginPage();

  URI ofTheRegistrationForm();

  /** The target of the logout form. The root page offers the form to an authenticated user. */
  URI ofTheLogoutAction();
}
