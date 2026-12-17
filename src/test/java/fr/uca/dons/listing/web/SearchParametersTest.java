package fr.uca.dons.listing.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import fr.uca.dons.listing.application.Cursor;
import fr.uca.dons.listing.application.SearchCriteria;
import fr.uca.dons.listing.domain.Condition;
import fr.uca.dons.listing.domain.Delivery;
import fr.uca.dons.listing.domain.Zone;
import fr.uca.dons.shared.PageDirection;
import fr.uca.dons.support.Req;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpStatus;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.ErrorResponseException;

class SearchParametersTest {

  private static final String LISTING = "5b0e8a52-7a43-4f0e-9b8c-2f6d1c3e4a10";
  private static final SearchCriteria NO_FILTER =
      new SearchCriteria(null, null, null, null, List.of(), null);

  private static MultiValueMap<String, String> query(Map<String, List<String>> parameters) {
    return new LinkedMultiValueMap<>(parameters);
  }

  @Test
  @Req("F-04")
  void readsEachFilterOfAnApiSearch() {
    MultiValueMap<String, String> query =
        query(
            Map.of(
                "q", List.of("table"),
                "zone", List.of("63"),
                "condition", List.of("for-parts"),
                "delivery", List.of("shipping"),
                "keyword", List.of("chene", "ronde")));

    assertThat(SearchParameters.ofApi(query))
        .isEqualTo(
            new SearchCriteria(
                "table",
                Zone.PUY_DE_DOME,
                Condition.FOR_PARTS,
                Delivery.SHIPPING,
                List.of("chene", "ronde"),
                null));
  }

  @Test
  @Req("F-04")
  void splitsTheKeywordsThatAFormSendsAsOneText() {
    assertThat(SearchParameters.ofPage(query(Map.of("keyword", List.of("chene, ronde")))))
        .isEqualTo(new SearchCriteria(null, null, null, null, List.of("chene", "ronde"), null));
  }

  @Test
  void countsAnEmptyValueAsAbsent() {
    MultiValueMap<String, String> query =
        query(
            Map.of(
                "q", List.of(" "),
                "zone", List.of(""),
                "condition", List.of(""),
                "delivery", List.of(""),
                "keyword", List.of(""),
                "after", List.of("")));

    assertThat(SearchParameters.ofPage(query)).isEqualTo(NO_FILTER);
  }

  @Test
  void readsTheCursorOfASearchPage() {
    assertThat(SearchParameters.ofPage(query(Map.of("before", List.of(LISTING)))).cursor())
        .isEqualTo(new Cursor(UUID.fromString(LISTING), PageDirection.BEFORE));
  }

  @Test
  void leavesTheCursorOutOfTheFilters() {
    assertThat(SearchParameters.ofFilters(query(Map.of("after", List.of(LISTING)))))
        .isEqualTo(NO_FILTER);
  }

  @Test
  void keepsATextOf100Characters() {
    String text = "a".repeat(100);

    assertThat(SearchParameters.ofApi(query(Map.of("q", List.of(text)))).text()).isEqualTo(text);
  }

  static Stream<Map<String, List<String>>> refusedQueries() {
    return Stream.of(
        Map.of("q", List.of("a".repeat(101))),
        Map.of("zone", List.of("99")),
        Map.of("condition", List.of("broken")),
        Map.of("delivery", List.of("by-drone")),
        Map.of("zone", List.of("15", "63")),
        Map.of("keyword", List.of("Chêne")),
        Map.of("keyword", IntStream.rangeClosed(1, 11).mapToObj(index -> "k" + index).toList()),
        Map.of("after", List.of("not-an-id")),
        Map.of("after", List.of(LISTING), "before", List.of(LISTING)));
  }

  @ParameterizedTest
  @MethodSource("refusedQueries")
  void refusesAQueryThatBreaksARuleWith400(Map<String, List<String>> parameters) {
    assertThatThrownBy(() -> SearchParameters.ofApi(query(parameters)))
        .isInstanceOfSatisfying(
            ErrorResponseException.class,
            refusal -> assertThat(refusal.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
  }
}
