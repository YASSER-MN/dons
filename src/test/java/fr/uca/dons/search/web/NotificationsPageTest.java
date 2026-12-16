package fr.uca.dons.search.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestSearches;
import fr.uca.dons.support.TestUsers;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class NotificationsPageTest extends FunctionalTest {

  /**
   * Dominique's fixture notifications in key order. The listing is IANA `related`, as in the HAL
   * form; `item` would name the notification itself, which has no HTML representation.
   */
  @Test
  @Req({"F-07", "H-10"})
  void showsListingOfEachNotification() {
    String path = contract.path("notifications", TestUsers.DOMINIQUE_ID);

    Http.Response response =
        http.get(path, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, dominique());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("private, no-cache");
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(response.header(HttpHeaders.ETAG)).startsWith("W/\"0-");
    assertThat(response.headerValues(HttpHeaders.LINK))
        .containsExactly(
            "<" + http.url(path) + ">;rel=\"alternate\";type=\"application/hal+json\"",
            "<" + http.url(path) + ">;rel=\"alternate\";type=\"application/atom+xml\"");
    assertThat(response.body())
        .contains("<html lang=\"fr\">", "<h1>Notifications</h1>")
        .containsOnlyOnce("<h1>")
        .contains(
            "<link rel=\"alternate\" type=\"application/hal+json\" href=\""
                + http.url(path)
                + "\">",
            "<link rel=\"alternate\" type=\"application/atom+xml\" href=\""
                + http.url(path)
                + "\">")
        .containsSubsequence(
            item(
                TestListings.BICYCLE_ID,
                "Vélo de ville",
                "2026-03-02T09:15:00Z",
                "2 mars 2026",
                TestSearches.DOMINIQUE_QUIET_SEARCH_ID),
            item(
                TestListings.BICYCLE_ID,
                "Vélo de ville",
                "2026-03-02T09:15:00Z",
                "2 mars 2026",
                TestSearches.DOMINIQUE_SEARCH_ID),
            item(
                TestListings.OLD_NEWEST_ID,
                "Jeu de société",
                "2026-01-10T09:00:00Z",
                "10 janvier 2026",
                TestSearches.DOMINIQUE_QUIET_SEARCH_ID),
            item(
                TestListings.OLD_SECOND_ID,
                "Vase en verre",
                "2026-01-10T09:00:00Z",
                "10 janvier 2026",
                TestSearches.DOMINIQUE_QUIET_SEARCH_ID))
        .doesNotContain("<form", "_csrf", "<script", "rel=\"next\"", "rel=\"prev\"");
  }

  private String item(
      String listingId, String title, String instant, String date, String searchId) {
    return "<li><a rel=\"related\" href=\""
        + http.url(contract.path("listing", listingId))
        + "\">"
        + title
        + "</a> Publiée le <time datetime=\""
        + instant
        + "\">"
        + date
        + "</time> <a href=\""
        + http.url(contract.path("search", TestUsers.DOMINIQUE_ID, searchId))
        + "\">Voir la recherche enregistrée</a></li>";
  }

  private String dominique() {
    return TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.DOMINIQUE));
  }
}
