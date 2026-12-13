package fr.uca.dons.social.web;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.time.Instant;

/** A listing that a user keeps. The links state the addresses, so the body does not repeat them. */
record FavoriteView(@JsonIgnore String self, Instant addedAt) {}
