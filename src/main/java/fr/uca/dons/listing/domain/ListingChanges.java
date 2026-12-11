package fr.uca.dons.listing.domain;

/** The values that the donor of a listing can change. */
public record ListingChanges(
    String title,
    String description,
    Condition condition,
    Zone zone,
    Delivery delivery,
    Keywords keywords,
    boolean given) {}
