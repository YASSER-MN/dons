package fr.uca.dons.identity.web;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;
import java.util.List;

/**
 * The link of the JSON representations states the address: the body does not repeat it. The link to
 * the favourites goes in the links, and stays in the view so that the tag tells the owner's
 * representation from the others.
 */
record UserView(
    @JsonIgnore String self,
    @JsonIgnore List<String> favorites,
    String displayName,
    Instant registeredAt) {}
