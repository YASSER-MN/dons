package fr.uca.dons.listing.web;

import fr.uca.dons.shared.web.Pagination;
import java.util.List;

/** One page of the keywords of the live listings, in alphabetical order. */
record KeywordListView(String self, Pagination pagination, List<KeywordView> items)
    implements VocabularyListView<KeywordView> {

  KeywordListView {
    items = List.copyOf(items);
  }
}
