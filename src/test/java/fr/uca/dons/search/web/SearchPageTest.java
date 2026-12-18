package fr.uca.dons.search.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Pages;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestSearches;
import fr.uca.dons.support.TestUsers;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponentsBuilder;

class SearchPageTest extends FunctionalTest {

  @Test
  @Req({"F-06", "H-10", "T-08"})
  void showsFiltersAndNotifyState() {
    String path = contract.path("search", TestUsers.CAMILLE_ID, TestSearches.CAMILLE_SEARCH_ID);

    Http.Response response =
        http.get(path, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, camille());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("private, no-cache");
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(response.header(HttpHeaders.ETAG)).startsWith("W/\"");
    assertThat(response.headerValues(HttpHeaders.LINK))
        .singleElement()
        .satisfies(link ->
            assertThat(link)
                .contains(
                    "<" + http.url(path) + ">",
                    "rel=\"alternate\"",
                    "type=\"application/prs.hal-forms+json\""));
    assertThat(response.body())
        .contains("<html lang=\"fr\">", "<h1>Recherche enregistrée</h1>")
        .containsOnlyOnce("<h1>")
        .contains(
            "<link rel=\"alternate\" type=\"application/prs.hal-forms+json\" href=\""
                + http.url(path)
                + "\">")
        .containsSubsequence(
            "<dt>Texte</dt><dd>vélo</dd>",
            "<dt>Zone</dt><dd>Puy-de-Dôme (63)</dd>",
            "<dt>Mots-clés</dt><dd>velo</dd><dd>enfant</dd>",
            "<dt>Notifications</dt><dd>Activées</dd>",
            "<a href=\"" + resultsOfCamille() + "\">Voir les résultats</a>")
        .doesNotContain("<form", "_csrf", "<script");
  }

  @Test
  void holdsTheResultsThenTheEditForm() {
    String path = contract.path("search", TestUsers.CAMILLE_ID, TestSearches.CAMILLE_SEARCH_ID);

    Http.Response page =
        http.get(path, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, camille());

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(Pages.actions(page.body()))
        .containsExactly(
            "<p><a href=\"" + resultsOfCamille() + "\">Voir les résultats</a></p>",
            "<p><a rel=\"edit-form\" href=\""
                + http.url(
                    contract.path(
                        "search-edit-form", TestUsers.CAMILLE_ID, TestSearches.CAMILLE_SEARCH_ID))
                + "\">Modifier la recherche</a></p>");
  }

  /**
   * JMustache writes {@code &} as {@code &amp;} and {@code =} as {@code &#x3D;} in an attribute
   * value.
   */
  private String resultsOfCamille() {
    return UriComponentsBuilder.fromUriString(http.url(contract.path("listings")))
        .queryParam("q", "vélo")
        .queryParam("zone", "63")
        .queryParam("keyword", "velo", "enfant")
        .encode()
        .toUriString()
        .replace("&", "&amp;")
        .replace("=", "&#x3D;");
  }

  @Test
  @Req("F-06")
  void showsNotifyOffWhenSearchDoesNotNotify() {
    String path = contract.path("search", TestUsers.DOMINIQUE_ID, TestSearches.DOMINIQUE_SEARCH_ID);
    String dominique = TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.DOMINIQUE));

    Http.Response response =
        http.get(path, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, dominique);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("private, no-cache");
    assertThat(response.body())
        .contains("<dt>Notifications</dt><dd>Désactivées</dd>")
        .doesNotContain("Activées", "<dt>Texte</dt>", "<dt>Zone</dt>", "<dt>Mots-clés</dt>");
  }

  @Test
  @Req({"F-08", "T-09"})
  void linksEditForm() {
    String path = contract.path("search", TestUsers.CAMILLE_ID, TestSearches.CAMILLE_SEARCH_ID);
    String form =
        http.url(
            contract.path(
                "search-edit-form", TestUsers.CAMILLE_ID, TestSearches.CAMILLE_SEARCH_ID));

    Http.Response response =
        http.get(path, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, camille());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("private, no-cache");
    assertThat(response.body())
        .containsOnlyOnce("rel=\"edit-form\"")
        .contains("<a rel=\"edit-form\" href=\"" + form + "\">Modifier la recherche</a>");
  }

  private String camille() {
    return TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE));
  }
}
