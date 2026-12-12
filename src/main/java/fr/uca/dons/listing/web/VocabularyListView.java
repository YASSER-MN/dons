package fr.uca.dons.listing.web;

import java.util.List;

interface VocabularyListView<E extends VocabularyView> extends VocabularyView {

  List<E> items();
}
