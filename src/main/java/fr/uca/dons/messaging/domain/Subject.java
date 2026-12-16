package fr.uca.dons.messaging.domain;

import java.util.UUID;

/** What a conversation is about. */
public sealed interface Subject {

  record OfListing(UUID listingId) implements Subject {}

  record OfLot(UUID lotId) implements Subject {}
}
