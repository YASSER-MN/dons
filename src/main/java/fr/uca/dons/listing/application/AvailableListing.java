package fr.uca.dons.listing.application;

import java.util.UUID;

/** A listing that a lot can take: live and not given. */
public record AvailableListing(UUID id, String title) {}
