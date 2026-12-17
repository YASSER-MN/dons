package fr.uca.dons.listing.web;

import fr.uca.dons.shared.web.MultiLineTexts;
import jakarta.validation.constraints.Size;

/** The fields of the form that publishes a listing. The keywords come as one text. */
record PublicationFormInput(
    @Size(max = ListingInput.TITLE_MAX_LENGTH) String title,
    @Size(max = ListingInput.DESCRIPTION_MAX_LENGTH) String description,
    @Size(max = KnownCode.MAX_LENGTH) String condition,
    @Size(max = KnownCode.MAX_LENGTH) String zone,
    @Size(max = KnownCode.MAX_LENGTH) String delivery,
    @Size(max = KeywordText.MAX_LENGTH) String keywords) {

  /** The bounds of the title and the description count the normalised text, as the API does. */
  PublicationFormInput {
    title = title == null ? null : title.strip();
    description = MultiLineTexts.normalized(description);
  }

  PublicationInput toInput() {
    return new PublicationInput(
        title, description, condition, zone, delivery, KeywordText.slugsOf(keywords));
  }
}
