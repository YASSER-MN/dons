package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestUsers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class ProblemTypeTest extends FunctionalTest {

  @Test
  @Req({"H-13", "H-07"})
  void returnsThePageOfTheValidationTypeInFrenchWithTheCacheOfTheRow() {
    Http.Response french = http.get(validation(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(french.code()).isEqualTo(200);
    assertThat(french.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(french.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("public, max-age=86400");
    assertThat(french.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(french.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(french.body())
        .contains("<html lang=\"fr\">", "<h1>Requête invalide</h1>")
        .containsOnlyOnce("<h1>")
        .contains(
            "<p>Le corps de la requête a été lu, mais une valeur au moins enfreint une règle.");
  }

  @Test
  @Req({"H-13", "T-10"})
  void returnsThePageOfTheValidationTypeInEnglishWhenAcceptLanguageIsEnglish() {
    Http.Response english =
        http.get(
            validation(), HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.ACCEPT_LANGUAGE, "en");

    assertThat(english.code()).isEqualTo(200);
    assertThat(english.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("public, max-age=86400");
    assertThat(english.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("en");
    assertThat(english.body())
        .contains(
            "<html lang=\"en\">",
            "<h1>Invalid request</h1>",
            "<p>The request body was read, but at least one value breaks a rule.");
  }

  @Test
  @Req("H-10")
  void returnsPrivateNoCacheForAnAuthenticatedUser() {
    Http.Response authenticated =
        http.get(
            validation(),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(authenticated.code()).isEqualTo(200);
    assertThat(authenticated.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("private, no-cache");
    assertThat(authenticated.body()).contains("<h1>Requête invalide</h1>");
  }

  @Test
  @Req("H-07")
  void returnsTheHeadersOfGetAndNoBodyOnHead() {
    Http.Response head = http.head(validation(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(head.code()).isEqualTo(200);
    assertThat(head.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(head.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("public, max-age=86400");
    assertThat(head.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(head.body()).isEmpty();
  }

  @Test
  @Req("H-11")
  void returns404ForAnUnknownCode() {
    Http.Response response =
        http.get(contract.path("problem", "no-such-type"), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(response.code()).isEqualTo(404);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(response.body()).contains("<h1>Non trouvé</h1>");
  }

  @Test
  @Req("T-04")
  void setsNoCookieOnAnonymousGet() {
    Http.Response response = http.get(validation(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.headerValues(HttpHeaders.SET_COOKIE)).isEmpty();
  }

  @ParameterizedTest
  @CsvSource({
    "other-donor, fr, Annonce d&#39;un autre donateur",
    "other-donor, en, Listing of another donor",
    "given-listing, fr, Annonce donnée",
    "given-listing, en, Given listing",
    "conversation-exists, fr, Conversation existante",
    "conversation-exists, en, Existing conversation"
  })
  void returns200ForEachConflictType(String code, String language, String title) {
    Http.Response page =
        http.get(
            contract.path("problem", code),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.ACCEPT_LANGUAGE,
            language);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo(language);
    assertThat(page.body()).contains("<h1>" + title + "</h1>");
  }

  private String validation() {
    return contract.path("problem", "validation");
  }
}
