package fr.uca.dons.listing.web;

import java.util.List;

/** A list of codes in the order of its enum. The name completes the message key of the title. */
record CodeListView(String name, String self, List<CodeView> items)
    implements VocabularyListView<CodeView> {

  CodeListView {
    items = List.copyOf(items);
  }
}
