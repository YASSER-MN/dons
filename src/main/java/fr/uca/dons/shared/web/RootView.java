package fr.uca.dons.shared.web;

import java.util.List;

/**
 * The entry point of the site: the links that a client starts from. Every request gets `listings`
 * and the four vocabularies; an anonymous one gets the links `login` and `registration`, an
 * authenticated one gets `me` and `logout`; the others are null.
 */
record RootView(
    String self,
    String listings,
    List<Vocabulary> vocabularies,
    String me,
    String login,
    String registration,
    String logout,
    boolean isAnonymous,
    boolean isAuthenticated) {

  RootView {
    vocabularies = List.copyOf(vocabularies);
  }

  /** The name is the relation of the link and completes the message key of its text. */
  record Vocabulary(String name, String href) {}
}
