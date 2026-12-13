package fr.uca.dons.social.domain;

import java.time.Instant;
import java.util.UUID;

public record Favorite(UUID userId, UUID listingId, Instant addedAt) {}
