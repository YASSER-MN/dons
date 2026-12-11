package fr.uca.dons.listing.web;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;
import java.util.List;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.server.core.Relation;

/**
 * A listing with its codes: the page turns each code into its label. The links of the JSON
 * representations state the addresses, so the body does not repeat them.
 */
// A registered relation (RFC 6573) keeps the HAL key free of the curie prefix.
@Relation(collectionRelation = IanaLinkRelations.ITEM_VALUE)
record ListingView(
    @JsonIgnore String self,
    @JsonIgnore String alternateType,
    @JsonIgnore String author,
    @JsonIgnore String collection,
    @JsonIgnore boolean canEdit,
    @JsonIgnore String editForm,
    String title,
    String description,
    String condition,
    String zone,
    String delivery,
    List<String> keywords,
    Instant publishedAt,
    boolean given) {}
