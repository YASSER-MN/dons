package fr.uca.dons.listing.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import fr.uca.dons.listing.application.ListingRepository;
import fr.uca.dons.listing.domain.Condition;
import fr.uca.dons.listing.domain.Delivery;
import fr.uca.dons.listing.domain.Keywords;
import fr.uca.dons.listing.domain.Listing;
import fr.uca.dons.listing.domain.ListingChanges;
import fr.uca.dons.listing.domain.Zone;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestUsers;
import java.time.Instant;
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
@Import(JdbcListingRepository.class)
class ListingRepositoryTest {

  private static final UUID ID = UUID.fromString("2c7e9f14-6b3a-4d85-a0f2-91e4c8d7b356");
  private static final UUID DONOR = UUID.fromString(TestUsers.CAMILLE_ID);

  // With microseconds: a coarser column would change the value.
  private static final Instant PUBLISHED_AT = Instant.parse("2026-11-02T09:15:00.123456Z");
  private static final Instant EDITED_AT = Instant.parse("2026-12-11T08:00:00.654321Z");
  private static final Instant DELETED_AT = Instant.parse("2026-12-11T09:30:00.000001Z");

  private static final ListingChanges CHANGES =
      new ListingChanges(
          "Chaise en hêtre",
          "Une chaise solide, un pied à recoller.",
          Condition.FOR_PARTS,
          Zone.HAUTE_LOIRE,
          Delivery.SHIPPING,
          new Keywords(List.of("hetre", "chaise")),
          false);

  private final ListingRepository listings;

  ListingRepositoryTest(@Autowired ListingRepository listings) {
    this.listings = listings;
  }

  @Test
  @Req("F-02")
  void findsAListingWithItsKeywordsInOrder() {
    listings.save(listing(null, null));

    assertThat(listings.findById(ID)).contains(listing(0L, null));
  }

  @Test
  @Req({"F-01", "T-03", "S-04"})
  void insertsANewListingWhenTheVersionIsNull() {
    Listing inserted = listings.save(listing(null, null));

    assertThat(inserted).isEqualTo(listing(0L, null));
    assertThat(listings.findById(ID)).contains(listing(0L, null));
  }

  @Test
  @Req({"F-02", "H-09"})
  void savesAnEditAndRaisesTheVersion() {
    Listing stored = listings.save(listing(null, null));

    Listing edited = listings.save(stored.edit(CHANGES, EDITED_AT));

    assertThat(edited.version()).isEqualTo(1L);
    assertThat(listings.findById(ID))
        .contains(
            new Listing(
                ID,
                DONOR,
                "Chaise en hêtre",
                "Une chaise solide, un pied à recoller.",
                Condition.FOR_PARTS,
                Zone.HAUTE_LOIRE,
                Delivery.SHIPPING,
                new Keywords(List.of("hetre", "chaise")),
                PUBLISHED_AT,
                EDITED_AT,
                false,
                null,
                1L));
  }

  @Test
  @Req("H-09")
  void refusesASaveWithAnOldVersion() {
    Listing stored = listings.save(listing(null, null));
    Listing edited = listings.save(stored.edit(CHANGES, EDITED_AT));

    assertThatThrownBy(() -> listings.save(stored))
        .isExactlyInstanceOf(OptimisticLockingFailureException.class);
    assertThat(listings.findById(ID)).contains(edited);
  }

  @Test
  @Req("H-11")
  void keepsTheTombstoneOfADeletedListing() {
    listings.save(listing(null, null));

    listings.save(listing(0L, DELETED_AT));

    assertThat(listings.findById(ID)).contains(listing(1L, DELETED_AT));
  }

  private static Listing listing(Long version, Instant deletedAt) {
    return new Listing(
        ID,
        DONOR,
        "Table en chêne",
        "Une table ronde de 120 cm, quatre places.",
        Condition.VERY_GOOD,
        Zone.PUY_DE_DOME,
        Delivery.HAND,
        new Keywords(List.of("table", "chene", "bois")),
        PUBLISHED_AT,
        PUBLISHED_AT,
        false,
        deletedAt,
        version);
  }
}
