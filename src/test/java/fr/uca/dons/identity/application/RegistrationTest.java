package fr.uca.dons.identity.application;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RegistrationTest {

  @Test
  void keepsTheUsernameAndThePasswordOutOfItsText() {
    Registration registration = new Registration("jeanne", "Jeanne Barret", "botanique-1766");

    assertThat(registration.toString())
        .isEqualTo("Registration[]")
        .doesNotContain("jeanne", "botanique-1766");
  }
}
