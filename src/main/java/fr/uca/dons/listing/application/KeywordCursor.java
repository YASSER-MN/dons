package fr.uca.dons.listing.application;

import fr.uca.dons.shared.PageDirection;

/**
 * The keyword at the edge of a page. The pages compare keywords with no lookup, so a keyword that
 * no live listing carries any more is still a position.
 */
public record KeywordCursor(String keyword, PageDirection direction) {}
