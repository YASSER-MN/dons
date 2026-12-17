package fr.uca.dons.search.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import fr.uca.dons.listing.domain.Condition;
import fr.uca.dons.listing.domain.Delivery;
import fr.uca.dons.listing.domain.Keywords;
import fr.uca.dons.listing.domain.Zone;
import fr.uca.dons.search.domain.Filters;
import fr.uca.dons.search.domain.SavedSearch;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.Errors;
import org.springframework.validation.FieldError;

class SearchInputTest {

  private static final Filters EVERY_FILTER =
      new Filters(
          "table",
          Zone.PUY_DE_DOME,
          Condition.FOR_PARTS,
          Delivery.SHIPPING,
          new Keywords(List.of("chene", "ronde")));

  private static final Filters NO_FILTER =
      new Filters(null, null, null, null, new Keywords(List.of()));

  private static SavedSearch stored(Filters filters) {
    return new SavedSearch(
        UUID.fromString("2f8c6a14-7d3b-4e95-a1c0-5b9e7f2d4c68"),
        UUID.fromString("b6e1d3f7-4a28-4c90-8f5d-1e7a3c9b2d04"),
        filters,
        true,
        Instant.parse("2026-12-01T10:00:00Z"),
        0L);
  }

  private static Errors changesIn(SearchInput input, Filters stored) {
    Errors errors = new BeanPropertyBindingResult(input, "input");
    input.rejectChangedFilters(stored(stored), errors);
    return errors;
  }

  @Test
  void readsEachFilterByItsCode() {
    SearchInput input =
        new SearchInput("table", "63", "for-parts", "shipping", List.of("chene", "ronde"), true);

    assertThat(input.toFilters()).isEqualTo(EVERY_FILTER);
  }

  @Test
  void countsABlankTextAsNoFilter() {
    assertThat(new SearchInput(" ", null, null, null, List.of(), true).toFilters())
        .isEqualTo(NO_FILTER);
  }

  @Test
  void countsAnAbsentFilterAsNoFilter() {
    assertThat(new SearchInput(null, null, null, null, null, true).toFilters())
        .isEqualTo(NO_FILTER);
  }

  @Test
  void stripsTheText() {
    assertThat(new SearchInput(" table ", null, null, null, null, true).text()).isEqualTo("table");
  }

  @Test
  void showsAStoredSearchAsTheInputThatWouldCreateIt() {
    assertThat(SearchInput.of(stored(EVERY_FILTER)))
        .isEqualTo(
            new SearchInput(
                "table", "63", "for-parts", "shipping", List.of("chene", "ronde"), true));
  }

  @Test
  void acceptsAChangeOfTheNotifySwitchAlone() {
    SearchInput silent =
        new SearchInput("table", "63", "for-parts", "shipping", List.of("chene", "ronde"), false);

    assertThat(changesIn(silent, EVERY_FILTER).hasErrors()).isFalse();
  }

  @Test
  void acceptsAbsentKeywordsWhenTheStoredSearchHasNone() {
    SearchInput withoutKeywords = new SearchInput(null, null, null, null, null, true);

    assertThat(changesIn(withoutKeywords, NO_FILTER).hasErrors()).isFalse();
  }

  static Stream<Arguments> changedFilters() {
    List<String> keywords = List.of("chene", "ronde");
    return Stream.of(
        arguments("text", new SearchInput("banc", "63", "for-parts", "shipping", keywords, true)),
        arguments("zone", new SearchInput("table", "15", "for-parts", "shipping", keywords, true)),
        arguments("condition", new SearchInput("table", "63", "good", "shipping", keywords, true)),
        arguments("delivery", new SearchInput("table", "63", "for-parts", "hand", keywords, true)),
        arguments(
            "keywords",
            new SearchInput(
                "table", "63", "for-parts", "shipping", List.of("ronde", "chene"), true)));
  }

  @ParameterizedTest
  @MethodSource("changedFilters")
  void refusesAChangedFilter(String field, SearchInput changed) {
    assertThat(changesIn(changed, EVERY_FILTER).getFieldErrors())
        .extracting(FieldError::getField, FieldError::getCode)
        .containsExactly(tuple(field, "Fixed"));
  }
}
