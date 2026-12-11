package fr.uca.dons.listing.web;

import fr.uca.dons.listing.domain.Listing;
import java.util.regex.Pattern;

/**
 * The fields of the edit form. The keywords come as one text, as the form shows them. The version
 * is the version of the listing that the form showed.
 */
record ListingFormInput(
    Long version,
    String title,
    String description,
    String condition,
    String zone,
    String delivery,
    String keywords,
    Boolean given) {

  /** The search form reads its keywords with the same separators as the edit form. */
  static final Pattern KEYWORD_SEPARATORS = Pattern.compile("[ ,]+");

  static ListingFormInput of(Listing listing) {
    return new ListingFormInput(
        listing.version(),
        listing.title(),
        listing.description(),
        listing.condition().code(),
        listing.zone().code(),
        listing.delivery().code(),
        String.join(" ", listing.keywords().slugs()),
        listing.given());
  }

  ListingInput toInput() {
    return new ListingInput(
        title,
        description,
        condition,
        zone,
        delivery,
        keywords == null
            ? null
            : KEYWORD_SEPARATORS.splitAsStream(keywords).filter(part -> !part.isEmpty()).toList(),
        given);
  }
}
