package fr.uca.dons.social.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import fr.uca.dons.shared.PageDirection;
import fr.uca.dons.social.application.LotCursor;
import fr.uca.dons.social.application.LotPage;
import fr.uca.dons.social.application.LotRepository;
import fr.uca.dons.social.domain.Lot;
import fr.uca.dons.social.domain.LotItem;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestLots;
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
@Import(JdbcLotRepository.class)
class JdbcLotRepositoryTest {

  private static final UUID CAMILLE = UUID.fromString(TestUsers.CAMILLE_ID);
  private static final UUID DOMINIQUE = UUID.fromString(TestUsers.DOMINIQUE_ID);

  private final LotRepository lots;

  JdbcLotRepositoryTest(@Autowired LotRepository lots) {
    this.lots = lots;
  }

  /**
   * The listing added first has the higher id, the given one stays, the deleted one is left out.
   */
  @Test
  void findsTheLotWithItsLiveListingsInOrder() {
    UUID id = UUID.fromString(TestLots.DOMINIQUE_REQUEST_ID);

    assertThat(lots.find(id))
        .contains(
            new Lot(
                id,
                DOMINIQUE,
                CAMILLE,
                Instant.parse("2026-06-11T08:00:00Z"),
                2,
                List.of(
                    new LotItem(
                        UUID.fromString(TestListings.OLD_NEWEST_ID), "Jeu de société", false),
                    new LotItem(UUID.fromString(TestListings.LAMP_ID), "Lampe de bureau", true))));
  }

  /** The two lots are newer than every other lot of dominique, so each fills one of the pages. */
  @Test
  void breaksTheTieOfTwoInstantsByTheIdInBothDirections() {
    Instant tie = Instant.parse("2100-01-01T08:00:00Z");
    Lot higher = emptyOffer("5d2c7e10-3b4a-4f6e-9a1b-7c8d9e0f1a02", tie);
    Lot lower = emptyOffer("5d2c7e10-3b4a-4f6e-9a1b-7c8d9e0f1a01", tie);
    lots.add(lower);
    lots.add(higher);

    assertThat(lots.list(DOMINIQUE, null, 1)).isEqualTo(new LotPage(List.of(higher), true, false));
    assertThat(lots.list(DOMINIQUE, new LotCursor(tie, higher.id(), PageDirection.AFTER), 1))
        .isEqualTo(new LotPage(List.of(lower), true, true));
    assertThat(lots.list(DOMINIQUE, new LotCursor(tie, lower.id(), PageDirection.BEFORE), 1))
        .isEqualTo(new LotPage(List.of(higher), true, false));
  }

  /** Another request wrote an item between the read of the lot and its deletion. */
  @Test
  void refusesToDeleteAnOldVersion() {
    Lot read =
        emptyOffer("5d2c7e10-3b4a-4f6e-9a1b-7c8d9e0f1a03", Instant.parse("2026-06-12T08:00:00Z"));
    lots.add(read);
    lots.addItem(
        read.id(), UUID.fromString(TestListings.MARKUP_ID), Instant.parse("2026-06-12T09:00:00Z"));

    assertThatThrownBy(() -> lots.delete(read))
        .isExactlyInstanceOf(OptimisticLockingFailureException.class);
    assertThat(lots.find(read.id())).map(Lot::version).contains(1L);
  }

  private static Lot emptyOffer(String id, Instant createdAt) {
    return new Lot(UUID.fromString(id), DOMINIQUE, DOMINIQUE, createdAt, 0, List.of());
  }
}
