package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Req;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.boot.info.BuildProperties;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.MediaType;

class ValidatorsTest {

  private record Page(String title, List<String> lines) {}

  private static final Page PAGE = new Page("a", List.of("b", "c"));

  private final Validators validators = builtAt("2026-12-08T10:00:00Z");

  @Test
  @Req("H-07")
  void returnsAnotherTagWhenTheViewModelChanges() {
    String tag = validators.strong(3, PAGE, MediaTypes.HAL_JSON, Locale.FRENCH);

    assertThat(
            validators.strong(
                3, new Page("a", List.of("b", "c")), MediaTypes.HAL_JSON, Locale.FRENCH))
        .isEqualTo(tag);
    assertThat(
            validators.strong(
                3, new Page("a", List.of("c", "b")), MediaTypes.HAL_JSON, Locale.FRENCH))
        .isNotEqualTo(tag);
    assertThat(validators.strong(4, PAGE, MediaTypes.HAL_JSON, Locale.FRENCH)).isNotEqualTo(tag);
    assertThat(validators.strong(3, PAGE, MediaTypes.HAL_JSON, Locale.ENGLISH)).isNotEqualTo(tag);
    assertThat(validators.strong(3, PAGE, MediaType.APPLICATION_JSON, Locale.FRENCH))
        .isNotEqualTo(tag);
  }

  @Test
  @Req("H-07")
  void returnsAStrongTagForJsonAndAWeakTagForHtml() {
    assertThat(validators.strong(3, PAGE, MediaTypes.HAL_JSON, Locale.FRENCH))
        .matches("\"3-[0-9a-f]{24}\"");
    assertThat(validators.weak(3, PAGE, MediaType.TEXT_HTML, Locale.FRENCH))
        .matches("W/\"3-[0-9a-f]{24}\"");
  }

  @Test
  @Req("H-07")
  void ignoresTheParametersOfTheMediaType() {
    assertThat(
            validators.strong(
                3, PAGE, MediaType.parseMediaType("application/json;charset=UTF-8"), Locale.FRENCH))
        .isEqualTo(validators.strong(3, PAGE, MediaType.APPLICATION_JSON, Locale.FRENCH));
  }

  @Test
  @Req("H-07")
  void returnsAnotherTagWhenTheBuildTimeChanges() {
    String tag = validators.strong(3, PAGE, MediaTypes.HAL_JSON, Locale.FRENCH);

    assertThat(builtAt("2026-12-08T10:00:00Z").strong(3, PAGE, MediaTypes.HAL_JSON, Locale.FRENCH))
        .isEqualTo(tag);
    assertThat(builtAt("2026-12-08T10:00:01Z").strong(3, PAGE, MediaTypes.HAL_JSON, Locale.FRENCH))
        .isNotEqualTo(tag);
  }

  @Test
  @Req("H-08")
  void usesTheSameBuildIdWhenNoBuildInformationExists() {
    String tag = withNoBuildInformation().strong(3, PAGE, MediaTypes.HAL_JSON, Locale.FRENCH);

    assertThat(withNoBuildInformation().strong(3, PAGE, MediaTypes.HAL_JSON, Locale.FRENCH))
        .isEqualTo(tag);
    assertThat(validators.strong(3, PAGE, MediaTypes.HAL_JSON, Locale.FRENCH)).isNotEqualTo(tag);
  }

  private static Validators builtAt(String time) {
    Properties entries = new Properties();
    entries.setProperty("time", time);
    DefaultListableBeanFactory beans = new DefaultListableBeanFactory();
    beans.registerSingleton("buildProperties", new BuildProperties(entries));
    return new Validators(beans.getBeanProvider(BuildProperties.class));
  }

  private static Validators withNoBuildInformation() {
    return new Validators(new DefaultListableBeanFactory().getBeanProvider(BuildProperties.class));
  }
}
