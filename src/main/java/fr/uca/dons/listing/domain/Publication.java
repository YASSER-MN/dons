package fr.uca.dons.listing.domain;

/** The values that a donor gives to publish a listing: a new listing is not given yet. */
public record Publication(
    String title,
    String description,
    Condition condition,
    Zone zone,
    Delivery delivery,
    Keywords keywords) {}
