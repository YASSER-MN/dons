package fr.uca.dons.social.web;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;
import java.util.List;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.server.core.Relation;

/**
 * The members left out of the JSON become links and embedded items; they are here so that the
 * entity tag, which comes from this record, changes when a listing of the lot does. The collection
 * is empty for a reader whose own lots do not hold this one, the template of the item URLs and the
 * edit form for a reader who is not the creator, and the conversation form for the donor of an
 * offer, who has nobody to write to.
 */
@Relation(collectionRelation = IanaLinkRelations.ITEM_VALUE)
record LotView(
    @JsonIgnore String self,
    String kind,
    Instant createdAt,
    @JsonIgnore String author,
    @JsonIgnore String donor,
    @JsonIgnore List<String> collection,
    @JsonIgnore List<String> itemTemplate,
    @JsonIgnore List<String> editForm,
    @JsonIgnore List<String> conversationForm,
    @JsonIgnore List<LotItemView> items,
    @JsonIgnore boolean hasTemplates,
    @JsonIgnore String alternateType) {}
