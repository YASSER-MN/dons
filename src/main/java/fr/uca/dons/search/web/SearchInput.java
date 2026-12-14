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
import fr.uca.dons.search.domain.SavedSearch;
import fr.uca.dons.shared.web.SingleLineText;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Objects;
import org.springframework.validation.Errors;

/**
 * The filters of a saved search and its notify switch, as a client creates or patches it: the
 * server sets the others. An absent filter is null, and a blank text is no filter, as in the query
 * of a listing search.
 */
record SearchInput(
    @Size(max = SearchCriteria.TEXT_MAX_LENGTH) @SingleLineText String text,
    @Size(max = KnownCode.MAX_LENGTH) @KnownCode(ZONE) String zone,
    @Size(max = KnownCode.MAX_LENGTH) @KnownCode(CONDITION) String condition,
    @Size(max = KnownCode.MAX_LENGTH) @KnownCode(DELIVERY) String delivery,
    @KeywordList List<String> keywords,
    @NotNull @JsonProperty("notify") Boolean notifies) {

  /** The message code of a changed filter: the bundles hold its text. */
  static final String FIXED = "Fixed";

  SearchInput {
    text = text == null || text.isBlank() ? null : text.strip();
  }

  /** The input that would create this search: the target of a merge patch (RFC 7396, section 1). */
  static SearchInput of(SavedSearch search) {
    Filters filters = search.filters();
    return new SearchInput(
        filters.text(),
        filters.zone() == null ? null : filters.zone().code(),
        filters.condition() == null ? null : filters.condition().code(),
        filters.delivery() == null ? null : filters.delivery().code(),
        filters.keywords().slugs(),
        search.notifies());
  }

  /**
   * Rejects each filter that differs from the one of the stored search: the filters are fixed when
   * the search is created. Both sides have the normalisation of this record, and the keywords keep
   * their order, which is stored.
   */
  void rejectChangedFilters(SavedSearch stored, Errors errors) {
    SearchInput kept = of(stored);
    rejectIfChanged("text", text, kept.text, errors);
    rejectIfChanged("zone", zone, kept.zone, errors);
    rejectIfChanged("condition", condition, kept.condition, errors);
    rejectIfChanged("delivery", delivery, kept.delivery, errors);
    rejectIfChanged("keywords", keywordList(), kept.keywordList(), errors);
  }

  private static void rejectIfChanged(String field, Object value, Object kept, Errors errors) {
    if (!Objects.equals(value, kept)) {
      errors.rejectValue(field, FIXED);
    }
  }

  private List<String> keywordList() {
    return keywords == null ? List.of() : keywords;
  }

  Filters toFilters() {
    return new Filters(
        text,
        zone == null ? null : Zone.fromCode(zone),
        condition == null ? null : Condition.fromCode(condition),
        delivery == null ? null : Delivery.fromCode(delivery),
        new Keywords(keywordList()));
  }
}
