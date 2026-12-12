package fr.uca.dons.listing.web;

import com.fasterxml.jackson.annotation.JsonIgnore;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.server.core.Relation;

/** A keyword in the list of keywords. A keyword is a text of the donors, so it has no label. */
@Relation(collectionRelation = IanaLinkRelations.ITEM_VALUE)
record KeywordView(@JsonIgnore String self, String slug) implements VocabularyView {}
