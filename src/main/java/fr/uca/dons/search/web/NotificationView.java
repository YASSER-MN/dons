package fr.uca.dons.search.web;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.server.core.Relation;

/** A notification: the title of the new listing and the instant of its publication. */
@Relation(collectionRelation = IanaLinkRelations.ITEM_VALUE)
record NotificationView(@JsonIgnore String self, String listingTitle, Instant createdAt) {}
