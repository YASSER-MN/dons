package fr.uca.dons.identity.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class AuthenticatedUserTest {

  @Test
  void keepsTheUsernameAndTheHashOutOfItsText() {
    AuthenticatedUser user =
        new AuthenticatedUser(
            UUID.fromString("7d2e9b40-1c5a-4f83-b6e2-0a9c4d8f3e17"),
            "jeanne",
            "{bcrypt}$2a$04$stored-hash");

    assertThat(user.toString())
        .isEqualTo("AuthenticatedUser[id=7d2e9b40-1c5a-4f83-b6e2-0a9c4d8f3e17]")
        .doesNotContain("jeanne", "stored-hash");
  }
}
