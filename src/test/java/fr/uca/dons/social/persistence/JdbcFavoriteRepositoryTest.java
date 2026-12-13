package fr.uca.dons.social.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.social.application.FavoriteRepository;
import fr.uca.dons.social.domain.Favorite;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestUsers;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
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
}
