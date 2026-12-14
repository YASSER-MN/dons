package fr.uca.dons.search.web;

import static fr.uca.dons.listing.web.KnownCode.CodeList.CONDITION;
import static fr.uca.dons.listing.web.KnownCode.CodeList.DELIVERY;
import static fr.uca.dons.listing.web.KnownCode.CodeList.ZONE;

import com.fasterxml.jackson.annotation.JsonProperty;
import fr.uca.dons.listing.application.SearchCriteria;
import fr.uca.dons.listing.domain.Condition;
import fr.uca.dons.listing.domain.Delivery;
import fr.uca.dons.listing.domain.Keywords;
import fr.uca.dons.listing.domain.Zone;
import fr.uca.dons.listing.web.KeywordList;
import fr.uca.dons.listing.web.KnownCode;
import fr.uca.dons.search.domain.Filters;
import fr.uca.dons.shared.web.SingleLineText;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

/**
 * The filters of a new saved search and its notify switch: the server sets the others. An absent
 * filter is null, and a blank text is no filter, as in the query of a listing search.
 */
record SearchInput(
    @Size(max = SearchCriteria.TEXT_MAX_LENGTH) @SingleLineText String text,
    @Size(max = KnownCode.MAX_LENGTH) @KnownCode(ZONE) String zone,
    @Size(max = KnownCode.MAX_LENGTH) @KnownCode(CONDITION) String condition,
    @Size(max = KnownCode.MAX_LENGTH) @KnownCode(DELIVERY) String delivery,
    @KeywordList List<String> keywords,
    @NotNull @JsonProperty("notify") Boolean notifies) {

  SearchInput {
    text = text == null || text.isBlank() ? null : text.strip();
  }

  Filters toFilters() {
    return new Filters(
        text,
        zone == null ? null : Zone.fromCode(zone),
        condition == null ? null : Condition.fromCode(condition),
        delivery == null ? null : Delivery.fromCode(delivery),
        new Keywords(keywords == null ? List.of() : keywords));
  }
}
