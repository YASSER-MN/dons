package fr.uca.dons.identity.web;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;

/**
 * The links of the JSON representations state the addresses: the body does not repeat them. The
 * links of the owner, null for any other reader, also make the tag of the owner's representation
 * differ from the others.
 */
record UserView(
    @JsonIgnore String self,
    @JsonIgnore OwnerLinks ownerLinks,
    String displayName,
    Instant registeredAt) {}
