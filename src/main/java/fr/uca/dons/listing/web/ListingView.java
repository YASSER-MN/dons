package fr.uca.dons.listing.web;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.server.core.Relation;

/**
 * A listing with its codes: the page turns each code into its label. The links stay out of the JSON
 * body, but in the view, with the favourite of the viewer and the offers that hold the listing, so
 * that the tag differs for each representation (RFC 9110, section 8.8.1).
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
    @JsonIgnore boolean hasTemplates,
    @JsonIgnore List<String> favorite,
    @JsonIgnore List<String> favoriteForm,
    @JsonIgnore boolean isFavorite,
    @JsonIgnore List<String> lotCreateForm,
    @JsonIgnore List<String> conversationForm,
    @JsonIgnore List<String> offers,
    UUID id,
    String title,
    String description,
    String condition,
    String zone,
    String delivery,
    List<String> keywords,
    Instant publishedAt,
    boolean given) {}
