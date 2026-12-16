package fr.uca.dons.social.web;

import fr.uca.dons.shared.web.Pagination;
import java.util.List;

/** One page of the lots page of a user, newest first. Its text form feeds the tag. */
record LotsPageView(String self, String createForm, Pagination pagination, List<LotView> items) {}
