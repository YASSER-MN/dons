package fr.uca.dons.social.web;

import static fr.uca.dons.support.Refusals.assertRefused;
import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestFavorites;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestUsers;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponentsBuilder;

class FavoritesPageTest extends FunctionalTest {

  private static final Pattern ITEM_LINK = Pattern.compile("<a rel=\"item\" href=\"([^\"]*)\">");

  @Test
  @Req({"F-10", "H-10"})
  void returnsTheFavoritesPageNewestFirst() {
    String path = contract.path("favorites", TestUsers.CAMILLE_ID);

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
                    "type=\"application/hal+json\""));
    assertThat(response.body())
        .contains("<html lang=\"fr\">", "<h1>Favoris</h1>")
        .containsOnlyOnce("<h1>")
        .contains(
            "<link rel=\"alternate\" type=\"application/hal+json\" href=\""
                + http.url(path)
                + "\">")
        .containsSubsequence(
            "<a rel=\"item\" href=\""
                + http.url(contract.path("listing", TestListings.PERCENT_ID))
                + "\">Pull 100% laine</a>",
            "<time datetime=\"" + TestFavorites.NEWER_ADDED_AT + "\">2 avril 2026</time>",
            "<a rel=\"item\" href=\""
                + http.url(contract.path("listing", TestListings.UNDERSCORE_AND_BACKSLASH_ID))
                + "\">Pot de fleur</a>",
            "<time datetime=\"" + TestFavorites.OLDER_ADDED_AT + "\">1 avril 2026</time>")
        .doesNotContain(http.url(contract.path("listing", TestListings.DELETED_ID)))
        .doesNotContain("<form", "_csrf", "<script");
  }

  @Test
  @Req("T-09")
  void marksEachResultWithTheItemRelation() {
    Http.Response response =
        http.get(
            contract.path("favorites", TestUsers.CAMILLE_ID),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.COOKIE,
            camille());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(ITEM_LINK.matcher(response.body()).results().map(link -> link.group(1)))
        .containsExactly(
            http.url(contract.path("listing", TestListings.PERCENT_ID)),
            http.url(contract.path("listing", TestListings.UNDERSCORE_AND_BACKSLASH_ID)));
  }

  @Test
  @Req("F-10")
  void returnsTheFavoritesPageInEnglish() {
    Http.Response response =
        http.get(
            contract.path("favorites", TestUsers.CAMILLE_ID),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.ACCEPT_LANGUAGE,
            "en",
            HttpHeaders.COOKIE,
            camille());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("en");
    assertThat(response.body())
        .contains("<html lang=\"en\">", "<h1>Favourites</h1>")
        .contains(
            "Added on <time datetime=\""
                + TestFavorites.NEWER_ADDED_AT
                + "\">April 2, 2026</time>");
  }

  @ParameterizedTest(name = "{0}")
  @ValueSource(strings = {BROWSER_ACCEPT, MediaType.APPLICATION_JSON_VALUE})
  @Req({"H-11", "H-12"})
  void returns404ForTheFavoritesOfAnotherUser(String accept) {
    Http.Response refused =
        http.get(
            contract.path("favorites", TestUsers.CAMILLE_ID),
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.AUTHORIZATION,
            TestUsers.DOMINIQUE.basic());

    assertRefused(refused, accept, 404, "Non trouvé");
    assertThat(refused.body()).doesNotContain("Pull 100% laine", "Pot de fleur");
  }

  @Test
  @Req("H-12")
  void returns303ToTheLoginPageForAnAnonymousBrowser() {
    String path = contract.path("favorites", TestUsers.CAMILLE_ID);

    Http.Response answer = http.get(path, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.header(HttpHeaders.LOCATION))
        .isEqualTo(
            UriComponentsBuilder.fromUriString(http.url(contract.path("login")))
                .queryParam("ref", URLEncoder.encode(path, StandardCharsets.UTF_8))
                .build(true)
                .toUriString());
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.headerValues(HttpHeaders.WWW_AUTHENTICATE)).isEmpty();
    assertThat(answer.body()).isEmpty();
  }

  private String camille() {
    return TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE));
  }
}
