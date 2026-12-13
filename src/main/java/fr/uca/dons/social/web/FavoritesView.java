package fr.uca.dons.social.web;

import fr.uca.dons.shared.web.Pagination;
import java.util.List;

/** One page of the favourites of a user, newest first. Its text form feeds the entity tag. */
record FavoritesView(String self, Pagination pagination, List<ListedFavoriteView> items) {}
