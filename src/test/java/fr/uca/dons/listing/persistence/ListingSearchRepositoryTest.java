package fr.uca.dons.listing.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import fr.uca.dons.listing.application.Cursor;
import fr.uca.dons.listing.application.KeywordCursor;
import fr.uca.dons.listing.application.KeywordPage;
import fr.uca.dons.listing.application.ListingSearch;
import fr.uca.dons.listing.application.ResultPage;
import fr.uca.dons.listing.application.SearchCriteria;
import fr.uca.dons.listing.domain.Condition;
import fr.uca.dons.listing.domain.Delivery;
import fr.uca.dons.listing.domain.Keywords;
import fr.uca.dons.listing.domain.Listing;
import fr.uca.dons.listing.domain.Zone;
import fr.uca.dons.shared.PageDirection;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestUsers;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@DataJdbcTest
// The database of the test profile, in PostgreSQL mode, not the default embedded one.
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import(JdbcListingSearch.class)
class ListingSearchRepositoryTest {

  // More than the rows of db/testdata, so that every live listing is on the first page.
  private static final int EVERY_ROW = 500;

  private static final SearchCriteria NO_CRITERION =
      new SearchCriteria(null, null, null, null, List.of(), null);

  private static final int KEYWORD_PAGE_SIZE = 2;

  private static final Instant TIE_PUBLISHED_AT = Instant.parse("2026-06-01T09:00:00Z");

  private final ListingSearch search;

  ListingSearchRepositoryTest(@Autowired ListingSearch search) {
    this.search = search;
  }

  @Test
  @Req("F-05")
  void returnsTheLiveListingsNewestFirstWithTheIdBreakingATie() {
    ResultPage page = search.find(NO_CRITERION, EVERY_ROW);

    List<Listing> listings = page.listings();
    assertThat(listings)
        .isSortedAccordingTo(
            Comparator.comparing(Listing::publishedAt)
                .thenComparing(listing -> listing.id().toString())
                .reversed());
    assertThat(listings).allMatch(listing -> listing.deletedAt() == null);
    assertThat(listings)
        .extracting(Listing::id)
        .doesNotContain(UUID.fromString(TestListings.DELETED_ID));
    assertThat(listings)
        .containsSequence(
            new Listing(
                UUID.fromString(TestListings.TIE_HIGHER_ID),
                UUID.fromString(TestUsers.DOMINIQUE_ID),
                "Table de jardin",
                "Une table de jardin pliante en métal.",
                Condition.GOOD,
                Zone.CANTAL,
                Delivery.SHIPPING,
                new Keywords(List.of("jardin", "metal")),
                TIE_PUBLISHED_AT,
                Instant.parse("2026-06-02T10:00:00Z"),
                false,
                null,
                0L),
            new Listing(
                UUID.fromString(TestListings.TIE_LOWER_ID),
                UUID.fromString(TestUsers.DOMINIQUE_ID),
                "Chaise de jardin",
                "Une chaise de jardin en métal.",
                Condition.FAIR,
                Zone.CANTAL,
                Delivery.HAND,
                new Keywords(List.of("jardin")),
                TIE_PUBLISHED_AT,
                TIE_PUBLISHED_AT,
                false,
                null,
                0L));
  }

  /**
   * Functional tests edit some fixture listings, so each case names a listing that no test writes
   * and checks the criterion on every result.
   */
  static Stream<Arguments> eachCriterionAlone() {
    return Stream.of(
        arguments(
            "zone",
            criteria(null, Zone.CANTAL, null, null, List.of()),
            (Predicate<Listing>) listing -> listing.zone() == Zone.CANTAL,
            TestListings.TIE_HIGHER_ID),
        arguments(
            "condition",
            criteria(null, null, Condition.FAIR, null, List.of()),
            (Predicate<Listing>) listing -> listing.condition() == Condition.FAIR,
            TestListings.MARKUP_ID),
        arguments(
            "delivery",
            criteria(null, null, null, Delivery.SHIPPING, List.of()),
            (Predicate<Listing>) listing -> listing.delivery() == Delivery.SHIPPING,
            TestListings.TIE_HIGHER_ID),
        arguments(
            "keyword",
            criteria(null, null, null, null, List.of("metal")),
            (Predicate<Listing>) listing -> listing.keywords().slugs().contains("metal"),
            TestListings.TIE_HIGHER_ID),
        arguments(
            "text in the title, in another case",
            criteria("ALERT", null, null, null, List.of()),
            (Predicate<Listing>) listing -> contains(listing, "alert"),
            TestListings.MARKUP_ID),
        arguments(
            "text in the description",
            criteria("trois vitesses", null, null, null, List.of()),
            (Predicate<Listing>) listing -> contains(listing, "trois vitesses"),
            TestListings.BICYCLE_ID));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("eachCriterionAlone")
  @Req("F-04")
  void filtersByEachCriterionAlone(
      String criterion, SearchCriteria criteria, Predicate<Listing> matches, String expectedId) {
    ResultPage page = search.find(criteria, EVERY_ROW);

    assertThat(page.listings()).isNotEmpty().allMatch(matches);
    assertThat(page.listings()).extracting(Listing::id).contains(UUID.fromString(expectedId));
  }

  /** The listing of the lower id matches the zone, the keyword and the text, not the rest. */
  @Test
  @Req("F-04")
  void combinesTheCriteriaWithAnd() {
    SearchCriteria criteria =
        criteria("jardin", Zone.CANTAL, Condition.GOOD, Delivery.SHIPPING, List.of("jardin"));

    ResultPage page = search.find(criteria, EVERY_ROW);

    assertThat(page.listings())
        .extracting(Listing::id)
        .contains(UUID.fromString(TestListings.TIE_HIGHER_ID))
        .doesNotContain(UUID.fromString(TestListings.TIE_LOWER_ID));
    assertThat(page.listings())
        .allMatch(listing ->
            contains(listing, "jardin")
                && listing.zone() == Zone.CANTAL
                && listing.condition() == Condition.GOOD
                && listing.delivery() == Delivery.SHIPPING
                && listing.keywords().slugs().contains("jardin"));
  }

  /**
   * Unescaped, `%` and `_` match every listing, and `\` escapes the closing `%`, so it matches the
   * listing with a percent sign and no backslash.
   */
  @ParameterizedTest(name = "{0}")
  @CsvSource(
      delimiter = '|',
      value = {
        "%|" + TestListings.PERCENT_ID,
        "_|" + TestListings.UNDERSCORE_AND_BACKSLASH_ID,
        "\\|" + TestListings.UNDERSCORE_AND_BACKSLASH_ID
      })
  @Req({"F-04", "S-04"})
  void escapesThePercentTheUnderscoreAndTheBackslashOfTheText(String character, String expectedId) {
    ResultPage page = search.find(criteria(character, null, null, null, List.of()), EVERY_ROW);

    assertThat(page.listings())
        .extracting(Listing::id)
        .containsExactly(UUID.fromString(expectedId));
  }

  static Stream<Arguments> criteriaHoldingSql() {
    return Stream.of(
        arguments(
            "text", criteria("' OR 1=1; DELETE FROM listings; --", null, null, null, List.of())),
        arguments(
            "keyword",
            criteria(null, null, null, null, List.of("x' OR 1=1; DELETE FROM listings; --"))));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("criteriaHoldingSql")
  @Req("S-04")
  void findsNothingAndChangesNothingWhenACriterionHoldsSql(
      String criterion, SearchCriteria criteria) {
    List<Listing> before = search.find(NO_CRITERION, EVERY_ROW).listings();

    ResultPage page = search.find(criteria, EVERY_ROW);

    assertThat(page.listings()).isEmpty();
    assertThat(search.find(NO_CRITERION, EVERY_ROW).listings()).isEqualTo(before);
  }

  /**
   * A page of one listing puts every pair of neighbours, the two listings of one instant included,
   * on a page boundary; a page of three shows the order inside a page read backwards.
   */
  @ParameterizedTest(name = "{0}, pages of {1}")
  @CsvSource({"AFTER, 1", "AFTER, 3", "BEFORE, 1", "BEFORE, 3"})
  @Req({"F-05", "H-15"})
  void readsThePagesAfterAndBeforeACursorWithoutGapOrRepeat(PageDirection direction, int size) {
    List<Listing> every = search.find(NO_CRITERION, EVERY_ROW).listings();

    List<Listing> read =
        direction == PageDirection.AFTER
            ? readForwards(size)
            : readBackwards(every.getLast(), size);

    assertThat(read).isEqualTo(every);
  }

  private List<Listing> readForwards(int size) {
    List<Listing> read = new ArrayList<>();
    ResultPage page = search.find(NO_CRITERION, size);
    assertThat(page.hasPrevious()).isFalse();
    read.addAll(page.listings());
    while (page.hasNext()) {
      Cursor cursor = new Cursor(page.listings().getLast().id(), PageDirection.AFTER);
      page = search.find(withCursor(cursor), size);
      assertThat(page.hasPrevious()).isTrue();
      read.addAll(page.listings());
    }
    return read;
  }

  private List<Listing> readBackwards(Listing last, int size) {
    List<Listing> read = new ArrayList<>(List.of(last));
    Cursor cursor = new Cursor(last.id(), PageDirection.BEFORE);
    ResultPage page;
    do {
      page = search.find(withCursor(cursor), size);
      assertThat(page.hasNext()).isTrue();
      read.addAll(0, page.listings());
      cursor = new Cursor(page.listings().getFirst().id(), PageDirection.BEFORE);
    } while (page.hasPrevious());
    return read;
  }

  /**
   * Pages of two keywords put each pair of neighbours on a boundary of one of the two readings. The
   * keywords of the tie rows are named because no test writes those rows.
   */
  @ParameterizedTest(name = "{0}")
  @CsvSource({"AFTER", "BEFORE"})
  void readsTheKeywordPagesAfterAndBeforeACursorWithoutGapOrRepeat(PageDirection direction) {
    List<String> every = search.keywords(null, EVERY_ROW).keywords();

    List<String> read =
        direction == PageDirection.AFTER
            ? readKeywordsForwards(KEYWORD_PAGE_SIZE)
            : readKeywordsBackwards(every.getLast(), KEYWORD_PAGE_SIZE);

    assertThat(every).contains("jardin", "metal").isSorted().doesNotHaveDuplicates();
    assertThat(read).isEqualTo(every);
  }

  @Test
  void tellsWhetherKeywordsFollowAndPrecedeThePage() {
    List<String> every = search.keywords(null, EVERY_ROW).keywords();
    KeywordCursor afterSecond = new KeywordCursor(every.get(1), PageDirection.AFTER);
    KeywordCursor beforeThird = new KeywordCursor(every.get(2), PageDirection.BEFORE);
    KeywordCursor afterThirdFromTheEnd =
        new KeywordCursor(every.get(every.size() - 3), PageDirection.AFTER);

    assertThat(every).contains("jardin", "metal").isSorted().doesNotHaveDuplicates();
    assertThat(search.keywords(afterSecond, KEYWORD_PAGE_SIZE))
        .isEqualTo(new KeywordPage(every.subList(2, 4), true, true));
    assertThat(search.keywords(beforeThird, KEYWORD_PAGE_SIZE))
        .isEqualTo(new KeywordPage(every.subList(0, 2), true, false));
    assertThat(search.keywords(afterThirdFromTheEnd, KEYWORD_PAGE_SIZE))
        .isEqualTo(new KeywordPage(every.subList(every.size() - 2, every.size()), false, true));
  }

  /** A keyword whose last listing was deleted is still a cursor in a link that a client holds. */
  @Test
  void startsAfterAKeywordThatNoListingCarries() {
    List<String> every = search.keywords(null, EVERY_ROW).keywords();
    KeywordCursor afterUnknown = new KeywordCursor("fauteuil", PageDirection.AFTER);

    KeywordPage page = search.keywords(afterUnknown, KEYWORD_PAGE_SIZE);

    assertThat(every).doesNotContain("fauteuil").contains("chaise", "jardin");
    assertThat(page.keywords()).containsExactly("jardin", "metal");
    assertThat(page.hasPrevious()).isTrue();
  }

  private List<String> readKeywordsForwards(int size) {
    List<String> read = new ArrayList<>();
    KeywordPage page = search.keywords(null, size);
    read.addAll(page.keywords());
    while (page.hasNext()) {
      page =
          search.keywords(new KeywordCursor(page.keywords().getLast(), PageDirection.AFTER), size);
      read.addAll(page.keywords());
    }
    return read;
  }

  private List<String> readKeywordsBackwards(String last, int size) {
    List<String> read = new ArrayList<>(List.of(last));
    KeywordCursor cursor = new KeywordCursor(last, PageDirection.BEFORE);
    KeywordPage page;
    do {
      page = search.keywords(cursor, size);
      read.addAll(0, page.keywords());
      cursor = new KeywordCursor(page.keywords().getFirst(), PageDirection.BEFORE);
    } while (page.hasPrevious());
    return read;
  }

  private static SearchCriteria withCursor(Cursor cursor) {
    return new SearchCriteria(null, null, null, null, List.of(), cursor);
  }

  private static SearchCriteria criteria(
      String text, Zone zone, Condition condition, Delivery delivery, List<String> keywords) {
    return new SearchCriteria(text, zone, condition, delivery, keywords, null);
  }

  private static boolean contains(Listing listing, String text) {
    return (listing.title() + " " + listing.description()).toLowerCase(Locale.ROOT).contains(text);
  }
}
