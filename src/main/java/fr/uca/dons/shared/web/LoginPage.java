package fr.uca.dons.shared.web;

import java.net.URI;

/**
 * Gives the link of the login page to the security chain and to the other features. The page
 * belongs to the identity feature, which depends on this package and not the reverse.
 */
public interface LoginPage {

  /** The link of the login page that leads back to the target after the login. */
  URI leadingBackTo(String target);
}
