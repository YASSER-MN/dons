package fr.uca.dons.search.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import fr.uca.dons.listing.domain.Condition;
import fr.uca.dons.listing.domain.Delivery;
import fr.uca.dons.listing.domain.Keywords;
import fr.uca.dons.listing.domain.Zone;
import fr.uca.dons.search.application.SavedSearchRepository;
import fr.uca.dons.search.application.SearchCursor;
import fr.uca.dons.search.application.SearchPage;
import fr.uca.dons.search.domain.Filters;
import fr.uca.dons.search.domain.SavedSearch;
import fr.uca.dons.shared.PageDirection;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestSearches;
import fr.uca.dons.support.TestUsers;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;

@DataJdbcTest
// The database of the test profile, in PostgreSQL mode, not the default embedded one.
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import(JdbcSavedSearchRepository.class)
class JdbcSavedSearchRepositoryTest {

  private static final UUID CAMILLE = UUID.fromString(TestUsers.CAMILLE_ID);
  private static final int EVERY_ROW = 100;

  // With microseconds: a coarser column would change the value.
  private static final Instant CREATED_AT = Instant.parse("2026-12-13T10:00:00.123456Z");

  private final SavedSearchRepository searches;

  JdbcSavedSearchRepositoryTest(@Autowired SavedSearchRepository searches) {
    this.searches = searches;
  }

  private static final Filters FILTERS =
      new Filters(
          "Lampe",
          Zone.ALLIER,
          Condition.VERY_GOOD,
          Delivery.SHIPPING,
          new Keywords(List.of("lampe", "bureau")));

  /** The transaction of the test removes the new search afterwards. */
  @Test
  @Req("F-06")
  void readsBackSavedSearchWithItsKeywordsAtVersionZero() {
    UUID id = UUID.randomUUID();

    searches.save(new SavedSearch(id, CAMILLE, FILTERS, true, CREATED_AT, null));

    assertThat(searches.find(id))
        .contains(new SavedSearch(id, CAMILLE, FILTERS, true, CREATED_AT, 0L));
  }

  /** The transaction of the test removes the new search afterwards. */
  @Test
  @Req("F-06")
  void pagesSearchesOfOneOwnerNewestFirst() {
    UUID id = UUID.randomUUID();

    searches.save(new SavedSearch(id, CAMILLE, FILTERS, true, CREATED_AT, null));
    List<SavedSearch> every = searches.list(CAMILLE, null, EVERY_ROW).searches();

    assertThat(every)
        .extracting(SavedSearch::id)
        .containsExactly(
            id,
            UUID.fromString(TestSearches.CAMILLE_SEARCH_ID),
            UUID.fromString(TestSearches.TIE_HIGHER_ID),
            UUID.fromString(TestSearches.TIE_LOWER_ID));
  }

  /** The keyword rows reference the search, so the search row goes only after them. */
  @Test
  void deletesSearchAndItsKeywords() {
    UUID id = UUID.randomUUID();
    SavedSearch saved =
        searches.save(new SavedSearch(id, CAMILLE, FILTERS, true, CREATED_AT, null));

    searches.delete(saved);

    assertThat(searches.find(id)).isEmpty();
  }

  /**
   * The search changed after it was read. The keyword rows that the failed delete removed come back
   * with the transaction of the caller, which this test does not end: it reads only the search row.
   */
  @Test
  void refusesDeleteWhenVersionIsStale() {
    UUID id = UUID.randomUUID();
    SavedSearch read = searches.save(new SavedSearch(id, CAMILLE, FILTERS, true, CREATED_AT, null));
    searches.save(new SavedSearch(id, CAMILLE, FILTERS, false, CREATED_AT, read.version()));

    assertThatThrownBy(() -> searches.delete(read))
        .isExactlyInstanceOf(OptimisticLockingFailureException.class);
    assertThat(searches.find(id)).map(SavedSearch::version).contains(1L);
  }

  /** A page of one ends between the two searches that share an instant. */
  @Test
  void keepsAStableOrderWhenTwoSearchesShareTheirInstant() {
    List<SavedSearch> read = new ArrayList<>();
    SearchPage page = searches.list(CAMILLE, null, 1);
    read.addAll(page.searches());
    while (page.hasNext()) {
      SavedSearch edge = page.searches().getLast();
      page =
          searches.list(
              CAMILLE, new SearchCursor(edge.createdAt(), edge.id(), PageDirection.AFTER), 1);
      read.addAll(page.searches());
    }

    assertThat(read)
        .extracting(SavedSearch::id)
        .containsExactly(
            UUID.fromString(TestSearches.CAMILLE_SEARCH_ID),
            UUID.fromString(TestSearches.TIE_HIGHER_ID),
            UUID.fromString(TestSearches.TIE_LOWER_ID));
  }
}
