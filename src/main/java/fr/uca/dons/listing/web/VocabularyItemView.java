package fr.uca.dons.listing.web;

/** One value of a vocabulary, with its list and the search of the listings that carry it. */
interface VocabularyItemView extends VocabularyView {

  String collection();

  String listings();
}
