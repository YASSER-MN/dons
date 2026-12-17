package fr.uca.dons.social.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.listing.application.AvailableListing;
import fr.uca.dons.support.TestListings;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LotChoiceTest {

  private static final UUID BICYCLE = UUID.fromString(TestListings.BICYCLE_ID);
  private static final UUID LAMP = UUID.fromString(TestListings.LAMP_ID);

  private static final List<AvailableListing> AVAILABLE =
      List.of(new AvailableListing(BICYCLE, "Vélo"), new AvailableListing(LAMP, "Lampe"));

  @Test
  void checksOnlyTheChosenListings() {
    assertThat(LotChoice.of(AVAILABLE, List.of(LAMP)))
        .containsExactly(
            new LotChoice(TestListings.BICYCLE_ID, "Vélo", false),
            new LotChoice(TestListings.LAMP_ID, "Lampe", true));
  }

  @Test
  void offersNoListingThatIsNoLongerAvailable() {
    UUID deleted = UUID.fromString(TestListings.DELETED_ID);

    assertThat(LotChoice.of(AVAILABLE, List.of(deleted)))
        .extracting(LotChoice::id)
        .containsExactly(TestListings.BICYCLE_ID, TestListings.LAMP_ID);
  }
}
