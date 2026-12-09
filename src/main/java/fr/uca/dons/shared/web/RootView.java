package fr.uca.dons.shared.web;

/**
 * The entry point of the site: the links that a client starts from. An anonymous request gets the
 * links `login` and `registration`, an authenticated one gets `me` and `logout`; the others are
 * null.
 */
record RootView(
    String self,
    String me,
    String login,
    String registration,
    String logout,
    boolean isAnonymous,
    boolean isAuthenticated) {}
