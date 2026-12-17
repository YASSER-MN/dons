package fr.uca.dons.social.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.social.domain.Favorite;
import fr.uca.dons.social.domain.FavoriteChoice;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestUsers;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class FavoriteServiceTest {

  private static final Instant NOW = Instant.parse("2026-12-13T10:00:00Z");
  private static final Instant EARLIER = Instant.parse("2026-12-01T08:30:00Z");

  private static final UUID OWNER = UUID.fromString(TestUsers.CAMILLE_ID);
  private static final UUID LISTING = UUID.fromString(TestListings.BICYCLE_ID);

  private final List<Favorite> stored = new ArrayList<>();

  private final FavoriteService service =
      new FavoriteService(new StoredFavorites(stored), Clock.fixed(NOW, ZoneOffset.UTC));

  private final CurrentUser owner = () -> OWNER;
  private final CurrentUser anotherUser = () -> UUID.fromString(TestUsers.DOMINIQUE_ID);

  @Test
  void addsAFavoriteAtTheTimeOfTheClock() {
    FavoriteService.Added added = service.add(owner, OWNER, LISTING);

    assertThat(added).isEqualTo(new FavoriteService.Added(new Favorite(OWNER, LISTING, NOW), true));
  }

  @Test
  void keepsTheFirstTimeWhenAFavoriteIsAddedAgain() {
    stored.add(new Favorite(OWNER, LISTING, EARLIER));

    FavoriteService.Added added = service.add(owner, OWNER, LISTING);

    assertThat(added)
        .isEqualTo(new FavoriteService.Added(new Favorite(OWNER, LISTING, EARLIER), false));
  }

  @Test
  void hidesAFavoriteFromAnotherUser() {
    stored.add(new Favorite(OWNER, LISTING, EARLIER));

    assertThatThrownBy(() -> service.find(anotherUser, OWNER, LISTING))
        .isInstanceOf(FavoriteNotFound.class);
  }

  @Test
  void hidesTheChoiceOfAFavoriteFromAnotherUser() {
    assertThatThrownBy(() -> service.choice(anotherUser, OWNER, LISTING))
        .isInstanceOf(FavoriteNotFound.class);
  }

  /** Every listing exists, and each pair is stored once. */
  private record StoredFavorites(List<Favorite> stored) implements FavoriteRepository {

    @Override
    public boolean add(Favorite favorite) {
      return find(favorite.userId(), favorite.listingId()).isEmpty() && stored.add(favorite);
    }

    @Override
    public Optional<Favorite> find(UUID userId, UUID listingId) {
      return stored.stream()
          .filter(favorite -> favorite.userId().equals(userId))
          .filter(favorite -> favorite.listingId().equals(listingId))
          .findFirst();
    }

    @Override
    public Optional<FavoriteChoice> choice(UUID userId, UUID listingId) {
      return Optional.of(new FavoriteChoice("Vélo", find(userId, listingId).isPresent()));
    }

    @Override
    public void remove(UUID userId, UUID listingId) {
      throw new AssertionError("No test removes a favourite.");
    }

    @Override
    public FavoritePage list(UUID userId, FavoriteCursor cursor, int size) {
      throw new AssertionError("No test lists the favourites.");
    }
  }
}
