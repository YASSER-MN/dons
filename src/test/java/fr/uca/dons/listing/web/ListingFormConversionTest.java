package fr.uca.dons.listing.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestUsers;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

class ListingFormConversionTest extends FunctionalTest {

  /** A request that does not take HTML gets 406 before its fields are read. */
  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "application/problem+json, text/html;q=0.5 | application/problem+json",
        BROWSER_ACCEPT + " | text/html"
      })
  void returns400WhenGivenIsNotABoolean(String accept, String expectedType) {
    String form = contract.path("listing-edit-form", TestListings.EDITED_ID);
    String listing = contract.path("listing", TestListings.EDITED_ID);
    String authCookie = TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE));
    String before = http.get(listing, HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE).body();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);

    Http.Response refused =
        http.send(
            HttpMethod.POST,
            form,
            TestUsers.fields(
                "_csrf",
                open.token(),
                "version",
                "0",
                "title",
                "Chaise donnée peut-être",
                "description",
                "Une chaise pliante en bois.",
                "condition",
                "good",
                "zone",
                "63",
                "delivery",
                "hand",
                "keywords",
                "chaise",
                "_given",
                "on",
                "given",
                "maybe"),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.COOKIE,
            authCookie + "; " + open.cookie());

    assertThat(refused.code()).isEqualTo(400);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.valueOf(expectedType)))
        .isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.body())
        .contains("Requête incorrecte")
        .doesNotContain("Exception", "maybe", "<form");
    assertThat(http.get(listing, HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE).body())
        .isEqualTo(before);
  }
}
