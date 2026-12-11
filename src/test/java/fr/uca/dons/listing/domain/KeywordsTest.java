package fr.uca.dons.listing.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import fr.uca.dons.support.Req;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class KeywordsTest {

  private static final String THIRTY_CHARACTERS = "abcdefghijklmnopqrstuvwxyz-012";

  @Test
  @Req("F-02")
  void keepsTheOrderOfTheSlugs() {
    List<String> slugs =
        List.of(
            "velo", "a", "2-roues", THIRTY_CHARACTERS, "enfant", "z", "bois", "-", "9", "rouge");

    assertThat(new Keywords(slugs).slugs()).containsExactlyElementsOf(slugs);
  }

  @ParameterizedTest
  @ValueSource(strings = {"Velo", "vélo", "velo rouge", "velo_route", "velo.", "a/b", "velo\n"})
  @Req("F-02")
  void refusesASlugWithAnotherCharacter(String slug) {
    assertThatThrownBy(() -> new Keywords(List.of("bois", slug)))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @Req("F-02")
  void refusesAnEmptySlug() {
    assertThatThrownBy(() -> new Keywords(List.of("bois", "")))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @Req("F-02")
  void refusesASlugLongerThan30Characters() {
    assertThatThrownBy(() -> new Keywords(List.of(THIRTY_CHARACTERS + "a")))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @Req("F-02")
  void refusesMoreThanTenSlugs() {
    List<String> slugs = List.of("a", "b", "c", "d", "e", "f", "g", "h", "i", "j", "k");

    assertThatThrownBy(() -> new Keywords(slugs)).isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  @Req("F-02")
  void refusesADuplicate() {
    assertThatThrownBy(() -> new Keywords(List.of("velo", "bois", "velo")))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
