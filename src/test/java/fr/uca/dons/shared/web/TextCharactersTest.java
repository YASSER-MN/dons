package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** XML 1.0, section 2.2: Char leaves out the surrogates, U+FFFE and U+FFFF. */
class TextCharactersTest {

  @ParameterizedTest
  @ValueSource(ints = {0xD800, 0xDFFF, 0xFFFE, 0xFFFF})
  void singleLineRefusesCharacterOutsideXml(int codePoint) {
    String text = "Commode " + Character.toString(codePoint) + " ancienne";

    assertThat(TextCharacters.isSingleLine(text)).isFalse();
  }

  @ParameterizedTest
  @ValueSource(ints = {0xD800, 0xDFFF, 0xFFFE, 0xFFFF})
  void multiLineRefusesCharacterOutsideXml(int codePoint) {
    String text = "Commode " + Character.toString(codePoint) + " ancienne";

    assertThat(TextCharacters.isMultiLine(text)).isFalse();
  }
}
