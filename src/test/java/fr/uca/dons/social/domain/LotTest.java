package fr.uca.dons.social.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class LotTest {

  private static final UUID LOT = UUID.fromString("3a7c1e5d-8b2f-4d6a-9e0c-4f1b7d3a5c21");
  private static final UUID DONOR = UUID.fromString("0f3d6a2e-91b4-4c57-8e2a-6b1f0d9c7e35");
  private static final UUID TAKER = UUID.fromString("71b5d9c3-2e4a-4f86-a0d7-9c3e1b5f7a42");
  private static final UUID OTHER_USER = UUID.fromString("c8e2f4a6-5d1b-4b39-8f7e-0a6c2d4e8b53");
  private static final UUID LISTING = UUID.fromString("5b0e8a52-7a43-4f0e-9b8c-2f6d1c3e4a10");
  private static final UUID OTHER_LISTING = UUID.fromString("9d4f7b21-3c6e-4a58-b1f0-e27a5c8d6b94");
  private static final Instant CREATED_AT = Instant.parse("2026-12-01T10:00:00Z");
  private static final LotItem TABLE = new LotItem(LISTING, "Table en chêne", false);

  private static Lot createdBy(UUID creator) {
    return new Lot(LOT, creator, DONOR, CREATED_AT, 0L, List.of(TABLE));
  }

  @Test
  void isAnOfferWhenItsDonorCreatedIt() {
    assertThat(createdBy(DONOR).isOffer()).isTrue();
  }

  @Test
  void isARequestWhenAnotherUserCreatedIt() {
    assertThat(createdBy(TAKER).isOffer()).isFalse();
  }

  @Test
  void letsEveryUserReadAnOffer() {
    assertThat(createdBy(DONOR).isReadableBy(OTHER_USER)).isTrue();
  }

  @Test
  void letsOnlyItsCreatorAndItsDonorReadARequest() {
    Lot request = createdBy(TAKER);

    assertThat(request.isReadableBy(TAKER)).isTrue();
    assertThat(request.isReadableBy(DONOR)).isTrue();
    assertThat(request.isReadableBy(OTHER_USER)).isFalse();
  }

  @Test
  void findsItsItemByTheListing() {
    assertThat(createdBy(DONOR).item(LISTING)).contains(TABLE);
  }

  @Test
  void findsNoItemForAListingThatItDoesNotHold() {
    assertThat(createdBy(DONOR).item(OTHER_LISTING)).isEmpty();
  }

  @Test
  void keepsItsItemsWhenTheGivenListChanges() {
    List<LotItem> given = new ArrayList<>(List.of(TABLE));
    Lot lot = new Lot(LOT, DONOR, DONOR, CREATED_AT, 0L, given);

    given.clear();

    assertThat(lot.items()).containsExactly(TABLE);
  }
}
