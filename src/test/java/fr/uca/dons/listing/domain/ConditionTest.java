package fr.uca.dons.listing.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import fr.uca.dons.support.Req;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ConditionTest {

  private static final List<String> CODES =
      List.of("new", "very-good", "good", "fair", "for-parts");

  @Test
  @Req("F-02")
  void mapsEachCodeOfTheListToOneCondition() {
    assertThat(CODES)
        .map(Condition::fromCode)
        .doesNotHaveDuplicates()
        .map(Condition::code)
        .containsExactlyElementsOf(CODES);
    assertThat(Condition.values()).hasSize(CODES.size());
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "New", "very_good", "excellent", " new", "new "})
  @Req("F-02")
  void refusesACodeOutsideTheList(String code) {
    assertThatThrownBy(() -> Condition.fromCode(code)).isInstanceOf(IllegalArgumentException.class);
  }
}
