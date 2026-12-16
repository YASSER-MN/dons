package fr.uca.dons.messaging.web;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;
import java.util.List;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.server.core.Relation;

/** The members left out of the JSON become links; they are here for the entity tag. */
@Relation(collectionRelation = IanaLinkRelations.ITEM_VALUE)
record ConversationView(
    @JsonIgnore String self,
    Instant createdAt,
    Instant lastMessageAt,
    @JsonIgnore String donor,
    @JsonIgnore String taker,
    @JsonIgnore List<String> about,
    @JsonIgnore String messages,
    @JsonIgnore String collection) {}
