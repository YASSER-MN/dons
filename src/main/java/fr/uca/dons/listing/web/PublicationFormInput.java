package fr.uca.dons.listing.web;

import jakarta.validation.constraints.Size;

/** The fields of the form that publishes a listing. The keywords come as one text. */
record PublicationFormInput(
    String title,
    String description,
    String condition,
    String zone,
    String delivery,
    @Size(max = ListingFormInput.KEYWORDS_TEXT_MAX_LENGTH) String keywords) {

  PublicationInput toInput() {
    return new PublicationInput(
        title, description, condition, zone, delivery, ListingFormInput.keywordsOf(keywords));
  }
}
