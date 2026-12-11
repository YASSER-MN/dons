package fr.uca.dons.listing.domain;

/**
 * A request on a listing that the rules of the listing refuse. No message: the web layer answers.
 */
public abstract sealed class ListingRefusal extends RuntimeException
    permits ListingNotFound, ListingDeleted, NotTheDonor, ListingGiven {}
