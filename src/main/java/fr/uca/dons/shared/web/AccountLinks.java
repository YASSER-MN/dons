package fr.uca.dons.shared.web;

import java.net.URI;
import java.util.UUID;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.LinkRelation;

/** The links to the account resources. The feature that owns the accounts builds them. */
public interface AccountLinks {

  /**
   * From a lot or a conversation to the person who gives the listings. No relation of the IANA
   * registry (RFC 8288) names that person: {@code author} names who made the linking resource.
   */
  LinkRelation DONOR = LinkRelation.of("donor");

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
