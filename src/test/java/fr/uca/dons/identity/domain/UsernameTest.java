package fr.uca.dons.identity.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import fr.uca.dons.support.Req;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class UsernameTest {

  @ParameterizedTest
  @ValueSource(
      strings = {"abc", "alice", "a-b_c", "user-2026", "012", "abcdefghijklmnopqrstuvwxyz0123"})
  @Req("F-14")
  void acceptsLowercaseLettersDigitsHyphenAndUnderscore(String value) {
    assertThat(new Username(value).value()).isEqualTo(value);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "",
        "ab",
        "abcdefghijklmnopqrstuvwxyz01234",
        "Alice",
        "al ice",
        "al.ice",
        "alicé",
        "alice\n",
        "a/b"
      })
  @Req("F-14")
  void refusesAnotherCharacterAndAWrongLength(String value) {
    assertThatThrownBy(() -> new Username(value)).isInstanceOf(IllegalArgumentException.class);
  }
}
