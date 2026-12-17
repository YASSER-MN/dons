package fr.uca.dons.search.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class NotificationTest {

  private static final Instant PUBLISHED_AT = Instant.parse("2026-12-01T10:00:00Z");
  private static final Instant EDITED_AT = Instant.parse("2026-12-03T18:30:00Z");

  private static Notification of(Instant createdAt, Instant listingUpdatedAt) {
    return new Notification(
        UUID.fromString("3a7c1e5d-8b2f-4d6a-9e0c-4f1b7d3a5c21"),
        UUID.fromString("5b0e8a52-7a43-4f0e-9b8c-2f6d1c3e4a10"),
        "Table en chêne",
        createdAt,
        listingUpdatedAt);
  }

  @Test
  void changesWhenItsListingIsEdited() {
    assertThat(of(PUBLISHED_AT, EDITED_AT).changedAt()).isEqualTo(EDITED_AT);
  }

  @Test
  void neverChangesBeforeItsCreation() {
    assertThat(of(EDITED_AT, PUBLISHED_AT).changedAt()).isEqualTo(EDITED_AT);
  }
}
