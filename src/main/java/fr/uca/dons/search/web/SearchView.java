package fr.uca.dons.search.web;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.List;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.server.core.Relation;

/** A saved search: its filters as codes, as the listing search reads them, and its switch. */
@Relation(collectionRelation = IanaLinkRelations.ITEM_VALUE)
record SearchView(
    @JsonIgnore String self,
    String text,
    String zone,
    String condition,
    String delivery,
    List<String> keywords,
    @JsonProperty("notify") boolean notifies,
    Instant createdAt) {}
