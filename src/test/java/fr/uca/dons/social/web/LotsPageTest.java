package fr.uca.dons.social.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestLots;
import fr.uca.dons.support.TestUsers;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class LotsPageTest extends FunctionalTest {

  @Test
  @Req("H-10")
  void showsTheLotsNewestFirst() {
    String path = contract.path("lots", TestUsers.CAMILLE_ID);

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
    assertThat(response.body())
        .contains("<html lang=\"fr\">", "<h1>Lots</h1>")
        .containsOnlyOnce("<h1>")
        .contains(
            "<link rel=\"alternate\" type=\"application/prs.hal-forms+json\" href=\""
                + http.url(path)
                + "\">")
        .containsSubsequence(
            "<dd>Demande</dd>",
            "<time datetime=\"2026-06-11T08:00:00Z\">11 juin 2026</time>",
            "<li>Jeu de société</li>",
            "<li>Lampe de bureau (objet déjà donné)</li>",
            "<a rel=\"item\" href=\""
                + http.url(contract.path("lot", TestLots.DOMINIQUE_REQUEST_ID))
                + "\">Voir le lot</a>",
            "<dd>Offre</dd>",
            "<time datetime=\"2026-06-10T08:00:00Z\">10 juin 2026</time>",
            "<a rel=\"item\" href=\""
                + http.url(contract.path("lot", TestLots.CAMILLE_OFFER_ID))
                + "\">Voir le lot</a>")
        .doesNotContain("<form", "_csrf", "<script");
  }

  @Test
  void linksToTheCreateForm() {
    Http.Response response =
        http.get(
            contract.path("lots", TestUsers.CAMILLE_ID),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.COOKIE,
            camille());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("private, no-cache");
    assertThat(response.body())
        .containsOnlyOnce(
            "<p><a rel=\"create-form\" href=\""
                + http.url(contract.path("lot-create-form", TestUsers.CAMILLE_ID))
                + "\">Créer un lot</a></p>");
  }

  @Test
  @Req("H-08")
  void returns304WithTheHeadersOfTheOkWhenTagIsCurrent() {
    String path = contract.path("lots", TestUsers.CAMILLE_ID);
    String cookie = camille();
    Http.Response ok =
        http.get(path, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, cookie);
    String tag = ok.header(HttpHeaders.ETAG);

    Http.Response notModified =
        http.get(
            path,
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.COOKIE,
            cookie,
            HttpHeaders.IF_NONE_MATCH,
            tag);

    assertThat(tag).startsWith("W/\"0-");
    assertThat(notModified.code()).isEqualTo(304);
    for (String name :
        List.of(
            HttpHeaders.ETAG,
            HttpHeaders.CACHE_CONTROL,
            HttpHeaders.CONTENT_LANGUAGE,
            HttpHeaders.LINK,
            HttpHeaders.VARY)) {
      assertThat(notModified.headerValues(name)).as(name).isEqualTo(ok.headerValues(name));
    }
    assertThat(notModified.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("private, no-cache");
    assertThat(notModified.body()).isEmpty();
  }

  private String camille() {
    return TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE));
  }
}
