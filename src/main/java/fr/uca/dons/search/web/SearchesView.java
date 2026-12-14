package fr.uca.dons.search.web;

import fr.uca.dons.shared.web.Pagination;
import java.util.List;

/** One page of the saved searches of a user, newest first. Its text form feeds the entity tag. */
record SearchesView(String self, Pagination pagination, List<SearchView> items) {}
