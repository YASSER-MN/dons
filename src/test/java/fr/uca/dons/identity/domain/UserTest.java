package fr.uca.dons.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class UserTest {

  @Test
  void keepsTheUsernameAndTheHashOutOfItsText() {
    User user =
        new User(
            UUID.fromString("7d2e9b40-1c5a-4f83-b6e2-0a9c4d8f3e17"),
            new Username("jeanne"),
            "Jeanne Barret",
            "{bcrypt}$2a$04$stored-hash",
            Instant.parse("2026-01-15T10:00:00Z"),
            0L);

    assertThat(user.toString())
        .isEqualTo("User[id=7d2e9b40-1c5a-4f83-b6e2-0a9c4d8f3e17]")
        .doesNotContain("jeanne", "stored-hash");
  }
}
