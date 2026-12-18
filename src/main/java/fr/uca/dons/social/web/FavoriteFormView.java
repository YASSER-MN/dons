package fr.uca.dons.social.web;

/**
 * The favourite form of one listing: the target of its POST, the way back to the listing, its
 * title, and whether the user keeps it already, which makes the button remove it with the delete
 * action.
 */
record FavoriteFormView(
    String action, String back, String deleteAction, String title, boolean favorite) {}
