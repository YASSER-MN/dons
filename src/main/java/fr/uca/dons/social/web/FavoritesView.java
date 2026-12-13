package fr.uca.dons.social.web;

import java.util.List;

/** The favourites of a user, newest first. Its text form feeds the entity tag. */
record FavoritesView(String self, List<ListedFavoriteView> items) {}
