package fr.uca.dons.listing.web;

import com.fasterxml.jackson.annotation.JsonIgnore;

/** One keyword, with the links to its list and to the listings that carry it. */
record KeywordItemView(
    @JsonIgnore String self,
    @JsonIgnore String collection,
    @JsonIgnore String listings,
    String slug)
    implements VocabularyItemView {}
