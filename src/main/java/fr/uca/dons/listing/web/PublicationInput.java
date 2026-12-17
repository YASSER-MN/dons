package fr.uca.dons.listing.web;

import static fr.uca.dons.listing.web.KnownCode.CodeList.CONDITION;
import static fr.uca.dons.listing.web.KnownCode.CodeList.DELIVERY;
import static fr.uca.dons.listing.web.KnownCode.CodeList.ZONE;

import fr.uca.dons.listing.domain.Condition;
import fr.uca.dons.listing.domain.Delivery;
import fr.uca.dons.listing.domain.Keywords;
import fr.uca.dons.listing.domain.Publication;
import fr.uca.dons.listing.domain.Zone;
import fr.uca.dons.shared.web.MultiLineText;
import fr.uca.dons.shared.web.MultiLineTexts;
import fr.uca.dons.shared.web.SingleLineText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/** The values of a new listing that its donor sends: the server sets the others (S-09). */
record PublicationInput(
    @NotBlank @Size(max = ListingInput.TITLE_MAX_LENGTH) @SingleLineText String title,
    @NotBlank @Size(max = ListingInput.DESCRIPTION_MAX_LENGTH) @MultiLineText String description,
    @NotNull @Size(max = KnownCode.MAX_LENGTH) @KnownCode(CONDITION) String condition,
    @NotNull @Size(max = KnownCode.MAX_LENGTH) @KnownCode(ZONE) String zone,
    @NotNull @Size(max = KnownCode.MAX_LENGTH) @KnownCode(DELIVERY) String delivery,
    @NotNull @KeywordList List<String> keywords) {

  PublicationInput {
    title = title == null ? null : title.strip();
    description = MultiLineTexts.normalized(description);
  }

  Publication toPublication() {
    return new Publication(
        title,
        description,
        Condition.fromCode(condition),
        Zone.fromCode(zone),
        Delivery.fromCode(delivery),
        new Keywords(keywords));
  }
}
