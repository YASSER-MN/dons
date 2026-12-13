package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestUsers;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

class FormContentTest extends FunctionalTest {

  /** S-02: a token in the form body of a PUT is not a token, since no HTML form sends a PUT. */
  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("S-02")
  void returns403WhenCsrfTokenIsOnlyInPutFormBody(String accept) {
    String listing = contract.path("listing", TestListings.EDITED_ID);
    String before = http.get(listing, HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE).body();
    String authCookie = TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE));
    TestUsers.OpenForm open =
        TestUsers.openForm(
            http,
            contract.path("listing-edit-form", TestListings.EDITED_ID),
            HttpHeaders.COOKIE,
            authCookie);

    Http.Response refused =
        http.send(
            HttpMethod.PUT,
            listing,
            TestUsers.fields("_csrf", open.token(), "title", "Chaise envoyée en formulaire"),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.COOKIE,
            authCookie + "; " + open.cookie());

    assertThat(refused.code()).isEqualTo(403);
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    if (BROWSER_ACCEPT.equals(accept)) {
      assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
      assertThat(refused.body()).contains("<h1>Interdit</h1>");
    } else {
      assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
          .isTrue();
      assertThat(JsonPath.<Integer>read(refused.body(), "$.status")).isEqualTo(403);
      assertThat(JsonPath.<String>read(refused.body(), "$.title")).isEqualTo("Interdit");
    }
    assertThat(http.get(listing, HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE).body())
        .isEqualTo(before);
  }
}
