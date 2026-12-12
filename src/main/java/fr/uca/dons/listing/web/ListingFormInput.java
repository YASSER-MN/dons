package fr.uca.dons.listing.web;

import fr.uca.dons.listing.domain.Listing;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.regex.Pattern;

/**
 * The fields of the edit form. The keywords come as one text, as the form shows them. The version
 * is the version of the listing that the form showed.
 */
record ListingFormInput(
    Long version,
    @Size(max = ListingInput.TITLE_MAX_LENGTH) String title,
    @Size(max = ListingInput.DESCRIPTION_MAX_LENGTH) String description,
    @Size(max = ListingInput.CODE_MAX_LENGTH) String condition,
    @Size(max = ListingInput.CODE_MAX_LENGTH) String zone,
    @Size(max = ListingInput.CODE_MAX_LENGTH) String delivery,
    @Size(max = ListingFormInput.KEYWORDS_TEXT_MAX_LENGTH) String keywords,
    Boolean given) {

  /** The search form and the create form read their keywords with the separators of this form. */
  static final Pattern KEYWORD_SEPARATORS = Pattern.compile("[ ,]+");

  /** Ten keywords of 30 characters, each pair separated by a comma and a space. */
  static final int KEYWORDS_TEXT_MAX_LENGTH = 318;

  /** The bounds of the title and the description count the stripped text, as the API does. */
  ListingFormInput {
    title = title == null ? null : title.strip();
    description = description == null ? null : description.strip();
  }

  /** The slugs of the keyword text of a form, or null when the form sent no such field. */
  static List<String> keywordsOf(String text) {
    return text == null
        ? null
        : KEYWORD_SEPARATORS.splitAsStream(text).filter(part -> !part.isEmpty()).toList();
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
        title, description, condition, zone, delivery, keywordsOf(keywords), given);
  }
}
