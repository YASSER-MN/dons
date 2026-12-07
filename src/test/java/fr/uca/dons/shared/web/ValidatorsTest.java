package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Req;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.MediaType;

class ValidatorsTest {

  private record Page(String title, List<String> lines) {}

  private static final Page PAGE = new Page("a", List.of("b", "c"));

  @Test
  @Req("H-07")
  void returnsAnotherTagWhenTheViewModelChanges() {
    String tag = Validators.strong(3, PAGE, MediaTypes.HAL_JSON, Locale.FRENCH);

    assertThat(
            Validators.strong(
                3, new Page("a", List.of("b", "c")), MediaTypes.HAL_JSON, Locale.FRENCH))
        .isEqualTo(tag);
    assertThat(
            Validators.strong(
                3, new Page("a", List.of("c", "b")), MediaTypes.HAL_JSON, Locale.FRENCH))
        .isNotEqualTo(tag);
    assertThat(Validators.strong(4, PAGE, MediaTypes.HAL_JSON, Locale.FRENCH)).isNotEqualTo(tag);
    assertThat(Validators.strong(3, PAGE, MediaTypes.HAL_JSON, Locale.ENGLISH)).isNotEqualTo(tag);
    assertThat(Validators.strong(3, PAGE, MediaType.APPLICATION_JSON, Locale.FRENCH))
        .isNotEqualTo(tag);
  }

  @Test
  @Req("H-07")
  void returnsAStrongTagForJsonAndAWeakTagForHtml() {
    assertThat(Validators.strong(3, PAGE, MediaTypes.HAL_JSON, Locale.FRENCH))
        .matches("\"3-[0-9a-f]{24}\"");
    assertThat(Validators.weak(3, PAGE, MediaType.TEXT_HTML, Locale.FRENCH))
        .matches("W/\"3-[0-9a-f]{24}\"");
  }

  @Test
  @Req("H-07")
  void ignoresTheParametersOfTheMediaType() {
    assertThat(
            Validators.strong(
                3, PAGE, MediaType.parseMediaType("application/json;charset=UTF-8"), Locale.FRENCH))
        .isEqualTo(Validators.strong(3, PAGE, MediaType.APPLICATION_JSON, Locale.FRENCH));
  }
}
