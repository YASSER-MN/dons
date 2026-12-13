package fr.uca.dons.listing.web;

import static fr.uca.dons.listing.web.KnownCode.CodeList.CONDITION;
import static fr.uca.dons.listing.web.KnownCode.CodeList.DELIVERY;
import static fr.uca.dons.listing.web.KnownCode.CodeList.ZONE;

import fr.uca.dons.listing.domain.Condition;
import fr.uca.dons.listing.domain.Delivery;
import fr.uca.dons.listing.domain.Keywords;
import fr.uca.dons.listing.domain.Listing;
import fr.uca.dons.listing.domain.ListingChanges;
import fr.uca.dons.listing.domain.Zone;
import fr.uca.dons.shared.web.MultiLineText;
import fr.uca.dons.shared.web.SingleLineText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** The full state of a listing that its donor sends. */
record ListingInput(
    @NotBlank @Size(max = ListingInput.TITLE_MAX_LENGTH) @SingleLineText String title,
    @NotBlank @Size(max = ListingInput.DESCRIPTION_MAX_LENGTH) @MultiLineText String description,
    @NotNull @Size(max = ListingInput.CODE_MAX_LENGTH) @KnownCode(CONDITION) String condition,
    @NotNull @Size(max = ListingInput.CODE_MAX_LENGTH) @KnownCode(ZONE) String zone,
    @NotNull @Size(max = ListingInput.CODE_MAX_LENGTH) @KnownCode(DELIVERY) String delivery,
    @NotNull @KeywordList List<String> keywords,
    @NotNull Boolean given) {

  static final int TITLE_MAX_LENGTH = 120;
  static final int DESCRIPTION_MAX_LENGTH = 4000;

  /** Above the longest code of the vocabularies, so that a longer value is refused by size. */
  static final int CODE_MAX_LENGTH = 20;

  ListingInput {
    title = title == null ? null : title.strip();
    description = description == null ? null : description.strip();
  }

  static ListingInput of(Listing listing) {
    return new ListingInput(
        listing.title(),
        listing.description(),
        listing.condition().code(),
        listing.zone().code(),
        listing.delivery().code(),
        listing.keywords().slugs(),
        listing.given());
  }

  ListingChanges toChanges() {
    return new ListingChanges(
        title,
        description,
        Condition.fromCode(condition),
        Zone.fromCode(zone),
        Delivery.fromCode(delivery),
        new Keywords(keywords),
        given);
  }
}
