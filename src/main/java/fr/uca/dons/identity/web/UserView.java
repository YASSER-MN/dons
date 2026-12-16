package fr.uca.dons.identity.web;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;
import java.util.List;

/**
 * The link of the JSON representations states the address: the body does not repeat it. The links
 * that only the owner gets, of which the page shows those to the lots and to the conversations,
 * stay in the view so that the tag tells the owner's representation from the others.
 */
record UserView(
    @JsonIgnore String self,
    @JsonIgnore List<String> ownerLinks,
    @JsonIgnore List<String> lots,
    @JsonIgnore List<String> conversations,
    String displayName,
    Instant registeredAt) {}
