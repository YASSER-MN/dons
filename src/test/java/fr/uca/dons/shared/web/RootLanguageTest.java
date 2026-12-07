package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;

class RootLanguageTest extends FunctionalTest {

  private static final String FRENCH_TITLE = "Plateforme de dons";
  private static final String ENGLISH_TITLE = "Donation platform";

  @Test
  @Req("T-10")
  void returnsFrenchWhenAcceptLanguageIsMissing() {
    Http.Response response = http.get(contract.path("root"), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertFrench(response);
  }

  @ParameterizedTest
  @ValueSource(strings = {"*", "en;q=0", "en;q=abc, ,;", "de", "de-DE, es;q=0.8"})
  @Req("T-10")
  void returnsFrenchWhenNoSupportedLanguageIsAcceptable(String acceptLanguage) {
    Http.Response response =
        http.get(
            contract.path("root"),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.ACCEPT_LANGUAGE,
            acceptLanguage);

    assertFrench(response);
  }

  @Test
  @Req("T-10")
  void returnsFrenchWhenAcceptLanguageIsARegionOfFrench() {
    Http.Response response =
        http.get(
            contract.path("root"),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.ACCEPT_LANGUAGE,
            "fr-CH");

    assertFrench(response);
  }

  @ParameterizedTest
  @ValueSource(strings = {"en", "en-GB", "de, en;q=0.5", "en-GB, fr;q=0.9"})
  @Req("T-10")
  void returnsEnglishWithContentLanguageEnWhenAcceptLanguageIsEnglish(String acceptLanguage) {
    Http.Response response =
        http.get(
            contract.path("root"),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.ACCEPT_LANGUAGE,
            acceptLanguage);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("en");
    assertThat(response.body()).contains("<html lang=\"en\">", ENGLISH_TITLE);
    assertThat(response.body()).doesNotContain(FRENCH_TITLE);
  }

  private static void assertFrench(Http.Response response) {
    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(response.body()).contains("<html lang=\"fr\">", FRENCH_TITLE);
    assertThat(response.body()).doesNotContain(ENGLISH_TITLE);
  }
}
