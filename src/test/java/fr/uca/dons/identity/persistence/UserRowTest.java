package fr.uca.dons.identity.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class UserRowTest {

  @Test
  void keepsTheUsernameAndTheHashOutOfItsText() {
    UserRow row =
        new UserRow(
            UUID.fromString("7d2e9b40-1c5a-4f83-b6e2-0a9c4d8f3e17"),
            "jeanne",
            "Jeanne Barret",
            "{bcrypt}$2a$04$stored-hash",
            Instant.parse("2026-01-15T10:00:00Z"),
            0L);

    assertThat(row.toString())
        .isEqualTo("UserRow[id=7d2e9b40-1c5a-4f83-b6e2-0a9c4d8f3e17]")
        .doesNotContain("jeanne", "stored-hash");
  }
}
