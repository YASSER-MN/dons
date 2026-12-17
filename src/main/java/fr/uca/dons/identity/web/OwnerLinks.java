package fr.uca.dons.identity.web;

import java.util.List;
import org.springframework.hateoas.Link;

/** The links that only the owner of a profile can follow, so only the owner gets them. */
record OwnerLinks(
    Link favorites, Link searches, Link notifications, Link lots, Link conversations) {

  List<Link> all() {
    return List.of(favorites, searches, notifications, lots, conversations);
  }
}
