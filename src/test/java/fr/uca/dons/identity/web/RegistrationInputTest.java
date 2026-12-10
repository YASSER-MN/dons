package fr.uca.dons.identity.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RegistrationInputTest {

  @Test
  void keepsTheUsernameAndThePasswordOutOfItsText() {
    RegistrationInput input = new RegistrationInput("jeanne", "Jeanne Barret", "botanique-1766");

    assertThat(input.toString())
        .isEqualTo("RegistrationInput[]")
        .doesNotContain("jeanne", "botanique-1766");
  }
}
