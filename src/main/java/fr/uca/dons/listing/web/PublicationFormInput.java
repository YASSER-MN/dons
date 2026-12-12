package fr.uca.dons.listing.web;

import jakarta.validation.constraints.Size;

/** The fields of the form that publishes a listing. The keywords come as one text. */
record PublicationFormInput(
    @Size(max = ListingInput.TITLE_MAX_LENGTH) String title,
    @Size(max = ListingInput.DESCRIPTION_MAX_LENGTH) String description,
    @Size(max = ListingInput.CODE_MAX_LENGTH) String condition,
    @Size(max = ListingInput.CODE_MAX_LENGTH) String zone,
    @Size(max = ListingInput.CODE_MAX_LENGTH) String delivery,
    @Size(max = ListingFormInput.KEYWORDS_TEXT_MAX_LENGTH) String keywords) {

  /** The bounds of the title and the description count the stripped text, as the API does. */
  PublicationFormInput {
    title = title == null ? null : title.strip();
    description = description == null ? null : description.strip();
  }

  PublicationInput toInput() {
    return new PublicationInput(
        title, description, condition, zone, delivery, ListingFormInput.keywordsOf(keywords));
  }
}
