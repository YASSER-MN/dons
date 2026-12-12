package fr.uca.dons.listing.web;

import java.util.List;

/** The keywords of the live listings, in alphabetical order. */
record KeywordListView(String self, List<KeywordView> items)
    implements VocabularyListView<KeywordView> {

  KeywordListView {
    items = List.copyOf(items);
  }
}
