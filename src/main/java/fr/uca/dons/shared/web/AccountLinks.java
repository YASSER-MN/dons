package fr.uca.dons.shared.web;

import java.net.URI;
import org.springframework.hateoas.Link;

/** What the entry resource offers about accounts. The feature that owns the accounts builds it. */
public interface AccountLinks {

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
