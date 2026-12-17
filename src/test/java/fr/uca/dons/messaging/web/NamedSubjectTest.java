package fr.uca.dons.messaging.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.messaging.domain.Subject;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestLots;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class NamedSubjectTest {

  private static final UUID LISTING = UUID.fromString(TestListings.BICYCLE_ID);
  private static final UUID LOT = UUID.fromString(TestLots.CAMILLE_OFFER_ID);

  @Test
  void isAboutTheListingWhenOnlyAListingIsNamed() {
    NamedSubject named = new NamedSubject(LISTING, null);

    assertThat(named.isOne()).isTrue();
    assertThat(named.toSubject()).isEqualTo(new Subject.OfListing(LISTING));
  }

  @Test
  void isAboutTheLotWhenOnlyALotIsNamed() {
    NamedSubject named = new NamedSubject(null, LOT);

    assertThat(named.isOne()).isTrue();
    assertThat(named.toSubject()).isEqualTo(new Subject.OfLot(LOT));
  }

  @Test
  void isNotOneSubjectWhenBothAreNamed() {
    NamedSubject named = new NamedSubject(LISTING, LOT);

    assertThat(named.isOne()).isFalse();
    assertThat(named.isNone()).isFalse();
  }

  @Test
  void isNoSubjectWhenNeitherIsNamed() {
    NamedSubject named = new NamedSubject(null, null);

    assertThat(named.isOne()).isFalse();
    assertThat(named.isNone()).isTrue();
  }
}
