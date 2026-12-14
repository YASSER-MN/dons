package fr.uca.dons.search.web;

import fr.uca.dons.listing.application.SearchCriteria;
import fr.uca.dons.listing.web.KeywordText;
import fr.uca.dons.listing.web.KnownCode;
import jakarta.validation.constraints.Size;

/** The fields of the create form of a saved search. The keywords are one text, as in a search. */
record SearchFormInput(
    @Size(max = SearchCriteria.TEXT_MAX_LENGTH) String text,
    @Size(max = KnownCode.MAX_LENGTH) String zone,
    @Size(max = KnownCode.MAX_LENGTH) String condition,
    @Size(max = KnownCode.MAX_LENGTH) String delivery,
    @Size(max = KeywordText.MAX_LENGTH) String keywords,
    Boolean notifies) {

  /** The bound of the text counts the stripped text, as the API does. */
  SearchFormInput {
    text = text == null ? null : text.strip();
  }

  /** A browser sends no field for an unchecked box, and an empty value for an empty select. */
  SearchInput toInput() {
    return new SearchInput(
        text,
        emptyAsAbsent(zone),
        emptyAsAbsent(condition),
        emptyAsAbsent(delivery),
        KeywordText.slugsOf(keywords),
        Boolean.TRUE.equals(notifies));
  }

  private static String emptyAsAbsent(String code) {
    return code == null || code.isEmpty() ? null : code;
  }
}
