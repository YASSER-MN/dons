package fr.uca.dons.listing.web;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;
import java.util.List;

/**
 * A listing with its codes: the page turns each code into its label. The links of the JSON
 * representations state the addresses, so the body does not repeat them.
 */
record ListingView(
    @JsonIgnore String self,
    @JsonIgnore String alternateType,
    @JsonIgnore String author,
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
