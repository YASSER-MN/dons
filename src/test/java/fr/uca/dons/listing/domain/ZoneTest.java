package fr.uca.dons.listing.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import fr.uca.dons.support.Req;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ZoneTest {

  private static final List<String> CODES = List.of("03", "15", "43", "63");

  @Test
  @Req("F-02")
  void mapsEachCodeOfTheListToOneZone() {
    assertThat(CODES)
        .map(Zone::fromCode)
        .doesNotHaveDuplicates()
        .map(Zone::code)
        .containsExactlyElementsOf(CODES);
    assertThat(Zone.values()).hasSize(CODES.size());
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "3", "01", "75", "63 ", "puy-de-dome"})
  @Req("F-02")
  void refusesACodeOutsideTheList(String code) {
    assertThatThrownBy(() -> Zone.fromCode(code)).isInstanceOf(IllegalArgumentException.class);
  }
}
