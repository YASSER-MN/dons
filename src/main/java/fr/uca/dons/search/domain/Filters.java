package fr.uca.dons.search.domain;

import fr.uca.dons.listing.domain.Condition;
import fr.uca.dons.listing.domain.Delivery;
import fr.uca.dons.listing.domain.Keywords;
import fr.uca.dons.listing.domain.Zone;

/**
 * The filters of a saved search, with the meaning of a listing search: a null filter and no keyword
 * match every listing.
 */
public record Filters(
    String text, Zone zone, Condition condition, Delivery delivery, Keywords keywords) {}
