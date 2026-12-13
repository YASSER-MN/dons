package fr.uca.dons.social.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.shared.PageDirection;
import fr.uca.dons.social.application.FavoriteCursor;
import fr.uca.dons.social.application.FavoritePage;
import fr.uca.dons.social.application.FavoriteRepository;
import fr.uca.dons.social.domain.Favorite;
import fr.uca.dons.social.domain.ListedFavorite;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestUsers;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

@DataJdbcTest
// The database of the test profile, in PostgreSQL mode, not the default embedded one.
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import(JdbcFavoriteRepository.class)
class JdbcFavoriteRepositoryTest {

  private static final UUID USER = UUID.fromString(TestUsers.DOMINIQUE_ID);
  private static final UUID CAMILLE = UUID.fromString(TestUsers.CAMILLE_ID);
  private static final int EVERY_ROW = 100;
  private static final UUID LISTING = UUID.fromString(TestListings.BICYCLE_ID);

  // With microseconds: a coarser column would change the value.
  private static final Instant ADDED_AT = Instant.parse("2026-12-13T10:00:00.123456Z");
  private static final Instant LATER = Instant.parse("2026-12-13T11:00:00Z");

  private final FavoriteRepository favorites;

  JdbcFavoriteRepositoryTest(@Autowired FavoriteRepository favorites) {
    this.favorites = favorites;
  }

  @Test
  @Req("F-10")
  void addsThePairOnceAndReportsThatItExisted() {
    boolean first = favorites.add(new Favorite(USER, LISTING, ADDED_AT));
    boolean second = favorites.add(new Favorite(USER, LISTING, LATER));

    assertThat(first).isTrue();
    assertThat(second).isFalse();
    assertThat(favorites.find(USER, LISTING)).contains(new Favorite(USER, LISTING, ADDED_AT));
  }

  @Test
  @Req("F-10")
  void removesThePair() {
    favorites.add(new Favorite(USER, LISTING, ADDED_AT));

    favorites.remove(USER, LISTING);

    assertThat(favorites.find(USER, LISTING)).isEmpty();
  }

  /**
   * Camille keeps two favourites of live listings; a third, newer one makes pages of one and of two
   * that end on each boundary. The transaction of the test removes it afterwards.
   */
  @ParameterizedTest(name = "{0}, size {1}")
  @CsvSource({"AFTER, 1", "AFTER, 2", "BEFORE, 1", "BEFORE, 2"})
  void readsThePagesAfterAndBeforeACursorWithoutGapOrRepeat(PageDirection direction, int size) {
    favorites.add(new Favorite(CAMILLE, LISTING, ADDED_AT));
    List<ListedFavorite> every = favorites.list(CAMILLE, null, EVERY_ROW).favorites();

    List<ListedFavorite> read =
        direction == PageDirection.AFTER
            ? readForwards(size)
            : readBackwards(every.getLast(), size);

    assertThat(every)
        .extracting(listed -> listed.favorite().listingId())
        .containsExactly(
            LISTING,
            UUID.fromString(TestListings.PERCENT_ID),
            UUID.fromString(TestListings.UNDERSCORE_AND_BACKSLASH_ID));
    assertThat(read).isEqualTo(every);
  }

  @Test
  void tellsWhetherFavoritesFollowAndPrecedeThePage() {
    favorites.add(new Favorite(CAMILLE, LISTING, ADDED_AT));
    List<ListedFavorite> every = favorites.list(CAMILLE, null, EVERY_ROW).favorites();

    assertThat(every)
        .extracting(listed -> listed.favorite().listingId())
        .containsExactly(
            LISTING,
            UUID.fromString(TestListings.PERCENT_ID),
            UUID.fromString(TestListings.UNDERSCORE_AND_BACKSLASH_ID));
    assertThat(favorites.list(CAMILLE, cursor(every.get(0), PageDirection.AFTER), 1))
        .isEqualTo(new FavoritePage(every.subList(1, 2), true, true));
    assertThat(favorites.list(CAMILLE, cursor(every.get(1), PageDirection.BEFORE), 1))
        .isEqualTo(new FavoritePage(every.subList(0, 1), true, false));
    assertThat(favorites.list(CAMILLE, cursor(every.get(1), PageDirection.AFTER), 1))
        .isEqualTo(new FavoritePage(every.subList(2, 3), false, true));
  }

  /** A page of one ends between the two favourites that share an instant. */
  @Test
  void keepsAStableOrderWhenTwoFavoritesShareTheirInstant() {
    UUID higher = UUID.fromString(TestListings.TIE_HIGHER_ID);
    UUID lower = UUID.fromString(TestListings.TIE_LOWER_ID);
    favorites.add(new Favorite(CAMILLE, lower, ADDED_AT));
    favorites.add(new Favorite(CAMILLE, higher, ADDED_AT));

    List<ListedFavorite> read = readForwards(1);

    assertThat(read)
        .extracting(listed -> listed.favorite().listingId())
        .containsExactly(
            higher,
            lower,
            UUID.fromString(TestListings.PERCENT_ID),
            UUID.fromString(TestListings.UNDERSCORE_AND_BACKSLASH_ID));
  }

  /** A client holds the next link of a page whose last favourite was removed since. */
  @Test
  void readsThePageAfterARemovedFavorite() {
    favorites.add(new Favorite(CAMILLE, LISTING, ADDED_AT));
    ListedFavorite edge = favorites.list(CAMILLE, null, 1).favorites().getFirst();
    favorites.remove(CAMILLE, LISTING);

    FavoritePage page = favorites.list(CAMILLE, cursor(edge, PageDirection.AFTER), 1);

    assertThat(edge.favorite()).isEqualTo(new Favorite(CAMILLE, LISTING, ADDED_AT));
    assertThat(page.favorites())
        .extracting(listed -> listed.favorite().listingId())
        .containsExactly(UUID.fromString(TestListings.PERCENT_ID));
    assertThat(page.hasNext()).isTrue();
    assertThat(page.hasPrevious()).isFalse();
  }

  private List<ListedFavorite> readForwards(int size) {
    List<ListedFavorite> read = new ArrayList<>();
    FavoritePage page = favorites.list(CAMILLE, null, size);
    read.addAll(page.favorites());
    while (page.hasNext()) {
      page = favorites.list(CAMILLE, cursor(page.favorites().getLast(), PageDirection.AFTER), size);
      read.addAll(page.favorites());
    }
    return read;
  }

  private List<ListedFavorite> readBackwards(ListedFavorite last, int size) {
    List<ListedFavorite> read = new ArrayList<>(List.of(last));
    FavoriteCursor cursor = cursor(last, PageDirection.BEFORE);
    FavoritePage page;
    do {
      page = favorites.list(CAMILLE, cursor, size);
      read.addAll(0, page.favorites());
      cursor = cursor(page.favorites().getFirst(), PageDirection.BEFORE);
    } while (page.hasPrevious());
    return read;
  }

  private static FavoriteCursor cursor(ListedFavorite edge, PageDirection direction) {
    return new FavoriteCursor(edge.favorite().addedAt(), edge.favorite().listingId(), direction);
  }
}
