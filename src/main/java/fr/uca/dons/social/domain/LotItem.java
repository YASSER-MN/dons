package fr.uca.dons.social.domain;

import java.util.UUID;

/** A listing of a lot, with the title and the given state that it has now. */
public record LotItem(UUID listingId, String title, boolean given) {}
