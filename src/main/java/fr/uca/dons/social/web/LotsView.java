package fr.uca.dons.social.web;

import fr.uca.dons.shared.web.Pagination;
import java.util.List;

/** One page of the lots of a user, newest first. Its text form feeds the entity tag. */
record LotsView(String self, Pagination pagination, List<LotView> items) {}
