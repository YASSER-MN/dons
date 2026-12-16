package fr.uca.dons.messaging.web;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.server.core.Relation;

/** The members left out of the JSON become links; they are here for the entity tag. */
@Relation(collectionRelation = IanaLinkRelations.ITEM_VALUE)
record MessageView(
    @JsonIgnore String self,
    String text,
    Instant createdAt,
    @JsonIgnore String author,
    @JsonIgnore String collection) {}
