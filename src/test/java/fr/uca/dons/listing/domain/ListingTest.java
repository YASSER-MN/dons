package fr.uca.dons.listing.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import fr.uca.dons.support.Req;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ListingTest {

  private static final UUID LISTING = UUID.fromString("5b0e8a52-7a43-4f0e-9b8c-2f6d1c3e4a10");
  private static final UUID DONOR = UUID.fromString("0f3d6a2e-91b4-4c57-8e2a-6b1f0d9c7e35");
  private static final Instant PUBLISHED_AT = Instant.parse("2026-11-02T09:15:00Z");
  private static final Instant UPDATED_AT = Instant.parse("2026-11-20T17:40:00Z");
  private static final Instant NOW = Instant.parse("2026-12-11T08:00:00Z");

  private static final ListingChanges CHANGES =
      new ListingChanges(
          "Chaise en hêtre",
          "Une chaise solide, un pied à recoller.",
          Condition.FOR_PARTS,
          Zone.HAUTE_LOIRE,
          Delivery.SHIPPING,
          new Keywords(List.of("chaise", "hetre")),
          true);

  private static Listing listing(boolean given) {
    return new Listing(
        LISTING,
        DONOR,
        "Table en chêne",
        "Une table ronde de 120 cm, quatre places.",
        Condition.GOOD,
        Zone.PUY_DE_DOME,
        Delivery.HAND,
        new Keywords(List.of("table", "chene")),
        PUBLISHED_AT,
        UPDATED_AT,
        given,
        null,
        3L);
  }

  @Test
  @Req("F-13")
  void refusesAnEditOfAGivenListing() {
    assertThatThrownBy(() -> listing(true).edit(CHANGES, NOW)).isInstanceOf(ListingGiven.class);
  }

  @Test
  @Req({"F-13", "S-09"})
  void keepsTheDonorAndThePublicationDateOnAnEdit() {
    assertThat(listing(false).edit(CHANGES, NOW))
        .isEqualTo(
            new Listing(
                LISTING,
                DONOR,
                "Chaise en hêtre",
                "Une chaise solide, un pied à recoller.",
                Condition.FOR_PARTS,
                Zone.HAUTE_LOIRE,
                Delivery.SHIPPING,
                new Keywords(List.of("chaise", "hetre")),
                PUBLISHED_AT,
                NOW,
                true,
                null,
                3L));
  }
}
