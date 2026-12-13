package fr.uca.dons.social.web;

/**
 * The favourite form of one listing: the target of its POST, the title of the listing, and whether
 * the user keeps it already, which makes the button remove it.
 */
record FavoriteFormView(String action, String title, boolean favorite) {}
