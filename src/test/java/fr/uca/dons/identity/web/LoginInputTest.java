package fr.uca.dons.identity.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class LoginInputTest {

  @Test
  void keepsTheUsernameAndThePasswordOutOfItsText() {
    LoginInput input = new LoginInput("jeanne", "botanique-1766");

    assertThat(input.toString())
        .isEqualTo("LoginInput[]")
        .doesNotContain("jeanne", "botanique-1766");
  }
}
