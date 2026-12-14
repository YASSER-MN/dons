package fr.uca.dons.listing.web;

import fr.uca.dons.listing.domain.Listing;
import jakarta.validation.constraints.Size;

/**
 * The fields of the edit form. The keywords come as one text, as the form shows them. The version
 * is the version of the listing that the form showed.
 */
record ListingFormInput(
    Long version,
    @Size(max = ListingInput.TITLE_MAX_LENGTH) String title,
    @Size(max = ListingInput.DESCRIPTION_MAX_LENGTH) String description,
    @Size(max = KnownCode.MAX_LENGTH) String condition,
    @Size(max = KnownCode.MAX_LENGTH) String zone,
    @Size(max = KnownCode.MAX_LENGTH) String delivery,
    @Size(max = KeywordText.MAX_LENGTH) String keywords,
    Boolean given) {

  /** The bounds of the title and the description count the stripped text, as the API does. */
  ListingFormInput {
    title = title == null ? null : title.strip();
    description = description == null ? null : description.strip();
  }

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
        title, description, condition, zone, delivery, KeywordText.slugsOf(keywords), given);
  }
}
