package fr.uca.dons.search.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestSearches;
import fr.uca.dons.support.TestUsers;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponentsBuilder;

class SearchesPageTest extends FunctionalTest {

  /**
   * JMustache writes {@code &} as {@code &amp;} and {@code =} as {@code &#x3D;} in an attribute
   * value. The link fills in the template variables of the relation {@code search} in their order.
   */
  @Test
  @Req({"F-06", "H-10"})
  void showsEachSearchWithLinkToResults() {
    String path = contract.path("searches", TestUsers.CAMILLE_ID);

    Http.Response response =
        http.get(path, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, camille());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("private, no-cache");
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(response.header(HttpHeaders.ETAG)).startsWith("W/\"0-");
    assertThat(response.headerValues(HttpHeaders.LINK))
        .singleElement()
        .satisfies(link ->
            assertThat(link)
                .contains(
                    "<" + http.url(path) + ">",
                    "rel=\"alternate\"",
                    "type=\"application/prs.hal-forms+json\""));
    String results =
        UriComponentsBuilder.fromUriString(http.url(contract.path("listings")))
            .queryParam("q", "vélo")
            .queryParam("zone", "63")
            .queryParam("keyword", "velo", "enfant")
            .encode()
            .toUriString();
    assertThat(response.body())
        .contains("<html lang=\"fr\">", "<h1>Recherches enregistrées</h1>")
        .containsOnlyOnce("<h1>")
        .contains(
            "<link rel=\"alternate\" type=\"application/prs.hal-forms+json\" href=\""
                + http.url(path)
                + "\">")
        .containsSubsequence(
            "<dt>Texte</dt><dd>vélo</dd>",
            "<dt>Zone</dt><dd>Puy-de-Dôme (63)</dd>",
            "<dt>Mots-clés</dt><dd>velo</dd><dd>enfant</dd>",
            "<a href=\""
                + results.replace("&", "&amp;").replace("=", "&#x3D;")
                + "\">Voir les résultats</a>",
            "<dt>Zone</dt><dd>Cantal (15)</dd>",
            "<dt>État</dt><dd>Bon état</dd>")
        .doesNotContain("<form", "_csrf", "<script");
  }

  @Test
  @Req("F-06")
  void linksCreateForm() {
    Http.Response response =
        http.get(
            contract.path("searches", TestUsers.CAMILLE_ID),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.COOKIE,
            camille());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.body())
        .containsOnlyOnce(
            "<p><a rel=\"create-form\" href=\""
                + http.url(contract.path("search-create-form", TestUsers.CAMILLE_ID))
                + "\">Enregistrer une recherche</a></p>");
  }

  /** Newest first: the fixture order of camille's searches. `item` is registered by RFC 6573. */
  @Test
  @Req("T-09")
  void linksEachSearchToItsPage() {
    String newest =
        http.url(contract.path("search", TestUsers.CAMILLE_ID, TestSearches.CAMILLE_SEARCH_ID));

    Http.Response response =
        http.get(
            contract.path("searches", TestUsers.CAMILLE_ID),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.COOKIE,
            camille());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("private, no-cache");
    assertThat(response.body())
        .containsSubsequence(
            "<a rel=\"item\" href=\"" + newest + "\">Voir la recherche</a>",
            "<a rel=\"item\" href=\""
                + http.url(
                    contract.path("search", TestUsers.CAMILLE_ID, TestSearches.TIE_HIGHER_ID))
                + "\">Voir la recherche</a>",
            "<a rel=\"item\" href=\""
                + http.url(contract.path("search", TestUsers.CAMILLE_ID, TestSearches.TIE_LOWER_ID))
                + "\">Voir la recherche</a>");
  }

  private String camille() {
    return TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE));
  }
}
