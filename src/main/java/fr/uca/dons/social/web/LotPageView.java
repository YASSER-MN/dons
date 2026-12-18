package fr.uca.dons.social.web;

/**
 * The page of one lot. A reader whose own lots do not hold it goes back to the listings.
 *
 * @param backKey the message key of the text of the link back
 */
record LotPageView(LotView lot, String back, String backKey) {}
