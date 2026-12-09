package fr.uca.dons.identity.application;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Req;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AuthenticatedUserTest {

  @Test
  @Req("S-07")
  void keepsTheUsernameAndTheHashOutOfItsText() {
    AuthenticatedUser user =
        new AuthenticatedUser(
            UUID.fromString("3f6c1c52-9a47-4c0e-8a0b-2d1e5f7a9b01"),
            "camille",
            "{bcrypt}$2a$04$stored-hash");

    assertThat(user.toString())
        .isEqualTo("AuthenticatedUser[id=3f6c1c52-9a47-4c0e-8a0b-2d1e5f7a9b01]")
        .doesNotContain("camille", "stored-hash");
  }
}
