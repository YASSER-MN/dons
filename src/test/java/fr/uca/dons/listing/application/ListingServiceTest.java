package fr.uca.dons.listing.application;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.listing.domain.Condition;
import fr.uca.dons.listing.domain.Delivery;
import fr.uca.dons.listing.domain.Keywords;
import fr.uca.dons.listing.domain.Listing;
import fr.uca.dons.listing.domain.Publication;
import fr.uca.dons.listing.domain.Zone;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestUsers;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ListingServiceTest {

  private static final Instant NOW = Instant.parse("2026-12-11T10:00:00.123456Z");

  private static final Publication PUBLICATION =
      new Publication(
          "Lampe de bureau",
          "Une lampe articulée, ampoule fournie.",
          Condition.GOOD,
          Zone.ALLIER,
          Delivery.HAND,
          new Keywords(List.of("lampe", "bureau")));

  private final List<Listing> saved = new ArrayList<>();

  private final ListingService service =
      new ListingService(
          new SavedListings(saved),
          new NoSearch(),
          listing -> {},
          Clock.fixed(NOW, ZoneOffset.UTC));

  private static final class NoSearch implements ListingSearch {

    @Override
    public ResultPage find(SearchCriteria criteria, int size) {
      throw new AssertionError("A publication does not search.");
    }

    @Override
    public KeywordPage keywords(KeywordCursor cursor, int size) {
      throw new AssertionError("A publication does not search.");
    }

    @Override
    public boolean isKeywordOfALiveListing(String keyword) {
      throw new AssertionError("A publication does not search.");
    }
  }

  @Test
  @Req({"F-01", "S-09"})
  void publishesWithANewIdTheDonorAndTheTimeOfTheClock() {
    Listing first = service.publish(() -> UUID.fromString(TestUsers.CAMILLE_ID), PUBLICATION);
    Listing second = service.publish(() -> UUID.fromString(TestUsers.CAMILLE_ID), PUBLICATION);

    assertThat(first.id()).isNotNull().isNotEqualTo(second.id());
    assertThat(saved)
        .containsExactly(
            new Listing(
                first.id(),
                UUID.fromString(TestUsers.CAMILLE_ID),
                "Lampe de bureau",
                "Une lampe articulée, ampoule fournie.",
                Condition.GOOD,
                Zone.ALLIER,
                Delivery.HAND,
                new Keywords(List.of("lampe", "bureau")),
                NOW,
                NOW,
                false,
                null,
                null),
            new Listing(
                second.id(),
                UUID.fromString(TestUsers.CAMILLE_ID),
                "Lampe de bureau",
                "Une lampe articulée, ampoule fournie.",
                Condition.GOOD,
                Zone.ALLIER,
                Delivery.HAND,
                new Keywords(List.of("lampe", "bureau")),
                NOW,
                NOW,
                false,
                null,
                null));
  }

  /** Keeps each listing as the service hands it over, and returns it as stored. */
  private record SavedListings(List<Listing> saved) implements ListingRepository {

    @Override
    public Listing save(Listing listing) {
      saved.add(listing);
      return listing;
    }

    @Override
    public Optional<Listing> findById(UUID id) {
      return Optional.empty();
    }

    @Override
    public List<AvailableListing> findAvailable(UUID donorId, int limit) {
      throw new AssertionError("A publication lists no available listing.");
    }
  }
}
