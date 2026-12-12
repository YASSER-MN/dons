package fr.uca.dons.listing.web;

import com.fasterxml.jackson.annotation.JsonIgnore;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.server.core.Relation;

/**
 * One code of a list, with its label in the language of the request. The links of the JSON
 * representations state the address, so the body does not repeat it.
 */
// A registered relation (RFC 6573) keeps the HAL key free of the curie prefix.
@Relation(collectionRelation = IanaLinkRelations.ITEM_VALUE)
record CodeView(@JsonIgnore String self, String code, String label) implements VocabularyView {}
