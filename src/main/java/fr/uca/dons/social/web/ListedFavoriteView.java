package fr.uca.dons.social.web;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.server.core.Relation;

/** A favourite in the list of a user, with the title of its listing so a client can show it. */
@Relation(collectionRelation = IanaLinkRelations.ITEM_VALUE)
record ListedFavoriteView(@JsonIgnore String self, String title, Instant addedAt) {}
