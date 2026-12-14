package fr.uca.dons.search.web;

import fr.uca.dons.shared.web.Pagination;
import java.util.List;

/** One page of the saved searches page of a user, newest first. Its text form feeds the tag. */
record SearchesPageView(String self, String createForm, Pagination pagination, List<Item> items) {

  /**
   * One saved search: its own page, its filters as codes, which the template turns into labels, and
   * the link to the listing search with these filters.
   */
  record Item(
      String self,
      String text,
      String zone,
      String condition,
      String delivery,
      List<String> keywords,
      boolean hasKeywords,
      String results) {}
}
