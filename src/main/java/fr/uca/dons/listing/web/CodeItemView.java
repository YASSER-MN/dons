package fr.uca.dons.listing.web;

import com.fasterxml.jackson.annotation.JsonIgnore;

/**
 * The links of the JSON representations state the addresses, so the body does not repeat them. The
 * name of the list completes the message key of the link to the list on the page.
 */
record CodeItemView(
    @JsonIgnore String name,
    @JsonIgnore String self,
    @JsonIgnore String collection,
    @JsonIgnore String listings,
    String code,
    String label)
    implements VocabularyItemView {}
