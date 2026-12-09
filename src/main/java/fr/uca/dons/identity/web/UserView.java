package fr.uca.dons.identity.web;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;

// The link of the JSON representations states the address: the body does not repeat it.
record UserView(@JsonIgnore String self, String displayName, Instant registeredAt) {}
