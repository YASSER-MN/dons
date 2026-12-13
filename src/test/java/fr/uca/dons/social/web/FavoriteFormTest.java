package fr.uca.dons.social.web;

import static fr.uca.dons.support.Refusals.assertRefused;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestUsers;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponentsBuilder;

class FavoriteFormTest extends FunctionalTest {

  @Test
  @Req({"F-10", "S-02"})
  void returnsTheFormWithTheListingAndAnAddButton() {
    String form = contract.path("favorite-form", TestUsers.CAMILLE_ID, TestListings.BICYCLE_ID);

    Http.Response page =
        http.get(form, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, camille());

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(page.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(page.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(page.body())
        .contains("<html lang=\"fr\">", "<h1>Vélo de ville</h1>")
        .containsOnlyOnce("<h1>")
        .containsOnlyOnce("<form method=\"post\" action=\"" + http.url(form) + "\">")
        .contains("<button type=\"submit\">Ajouter aux favoris</button>")
        .doesNotContain("name=\"action\"");
    Matcher field = TestUsers.CSRF_FIELD.matcher(page.body());
    assertThat(field.find()).as("the hidden CSRF field").isTrue();
    assertThat(field.group(1)).isNotBlank();
  }

  @Test
  @Req("F-10")
  void returnsTheFormWithARemoveButtonWhenTheListingIsAFavorite() {
    String form = contract.path("favorite-form", TestUsers.CAMILLE_ID, TestListings.PERCENT_ID);

    Http.Response page =
        http.get(form, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, camille());

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(page.body())
        .contains("<h1>Pull 100% laine</h1>")
        .containsOnlyOnce("<form method=\"post\" action=\"" + http.url(form) + "\">")
        .containsOnlyOnce("<input type=\"hidden\" name=\"action\" value=\"delete\">")
        .contains("<button type=\"submit\">Retirer des favoris</button>")
        .doesNotContain("Ajouter aux favoris");
    Matcher field = TestUsers.CSRF_FIELD.matcher(page.body());
    assertThat(field.find()).as("the hidden CSRF field").isTrue();
    assertThat(field.group(1)).isNotBlank();
  }

  static Stream<Arguments> missingForms() {
    return Stream.of(
        Arguments.of(TestUsers.DOMINIQUE, TestListings.BICYCLE_ID),
        Arguments.of(TestUsers.CAMILLE, TestListings.NO_SUCH_ID),
        Arguments.of(TestUsers.CAMILLE, TestListings.DELETED_ID));
  }

  @ParameterizedTest(name = "{index} {1}")
  @MethodSource("missingForms")
  @Req({"H-11", "H-12"})
  void returns404ForAnUnknownListingOrAnotherUser(TestUsers.Account viewer, String listingId) {
    String form = contract.path("favorite-form", TestUsers.CAMILLE_ID, listingId);
    String credentials = viewer.basic();

    Http.Response missing =
        http.get(form, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.AUTHORIZATION, credentials);
    Http.Response missingForJson =
        http.get(
            form,
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            credentials);

    assertRefused(missing, BROWSER_ACCEPT, 404, "Non trouvé");
    assertThat(missing.body()).doesNotContain("Vélo de ville", "<form");
    assertThat(missingForJson.code()).isEqualTo(406);
    assertThat(
            missingForJson.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
  }

  static Stream<Arguments> missingFormsForAPost() {
    return Stream.of(
        Arguments.of(TestUsers.DOMINIQUE, TestUsers.DOMINIQUE_ID, TestListings.BICYCLE_ID),
        Arguments.of(TestUsers.CAMILLE, TestUsers.CAMILLE_ID, TestListings.NO_SUCH_ID),
        Arguments.of(TestUsers.CAMILLE, TestUsers.CAMILLE_ID, TestListings.DELETED_ID));
  }

  @ParameterizedTest(name = "{index} {2}")
  @MethodSource("missingFormsForAPost")
  @Req({"H-11", "H-12"})
  void returns404WhenThePostNamesAnUnknownListingOrAnotherUser(
      TestUsers.Account viewer, String viewerId, String listingId) {
    String form = contract.path("favorite-form", TestUsers.CAMILLE_ID, listingId);
    String authCookie = TestUsers.authCookie(TestUsers.login(http, contract, viewer));
    TestUsers.OpenForm open =
        TestUsers.openForm(
            http,
            contract.path("favorite-form", viewerId, TestListings.BICYCLE_ID),
            HttpHeaders.COOKIE,
            authCookie);
    String cookies = authCookie + "; " + open.cookie();

    Http.Response missing = post(form, cookies, "_csrf", open.token());
    Http.Response missingForJson =
        http.send(
            HttpMethod.POST,
            form,
            TestUsers.fields("_csrf", open.token()),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.COOKIE,
            cookies);

    assertRefused(missing, BROWSER_ACCEPT, 404, "Non trouvé");
    assertThat(missing.body()).doesNotContain("Vélo de ville", "<form");
    assertThat(missingForJson.code()).isEqualTo(406);
    assertThat(
            missingForJson.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    Http.Response stored =
        http.get(
            contract.path("favorite", TestUsers.CAMILLE_ID, TestListings.BICYCLE_ID),
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());
    assertThat(stored.code()).isEqualTo(404);
  }

  @ParameterizedTest
  @ValueSource(strings = {"GET", "HEAD"})
  @Req("H-12")
  void returns303ToTheLoginPageForAnAnonymousBrowser(String method) {
    String form = contract.path("favorite-form", TestUsers.CAMILLE_ID, TestListings.BICYCLE_ID);

    Http.Response answer =
        http.send(HttpMethod.valueOf(method), form, null, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.header(HttpHeaders.LOCATION)).isEqualTo(loginWithRef(form));
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.headerValues(HttpHeaders.WWW_AUTHENTICATE)).isEmpty();
    assertThat(answer.headerValues(HttpHeaders.SET_COOKIE)).isEmpty();
    assertThat(answer.body()).isEmpty();
  }

  @Test
  @Req("H-12")
  void returns303ToTheLoginPageWhenAnAnonymousBrowserPostsTheForm() {
    String form = contract.path("favorite-form", TestUsers.CAMILLE_ID, TestListings.BICYCLE_ID);
    String favorite = contract.path("favorite", TestUsers.CAMILLE_ID, TestListings.BICYCLE_ID);
    TestUsers.OpenForm open = TestUsers.openLoginForm(http, contract);

    Http.Response answer = post(form, open.cookie(), "_csrf", open.token());

    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.header(HttpHeaders.LOCATION)).isEqualTo(loginWithRef(form));
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.headerValues(HttpHeaders.WWW_AUTHENTICATE)).isEmpty();
    assertThat(answer.headerValues(HttpHeaders.SET_COOKIE)).isEmpty();
    assertThat(answer.body()).isEmpty();
    Http.Response stored =
        http.get(
            favorite,
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());
    assertThat(stored.code()).isEqualTo(404);
  }

  @Test
  @Req("H-12")
  void returns401ForAnAnonymousApiClient() {
    String form = contract.path("favorite-form", TestUsers.CAMILLE_ID, TestListings.BICYCLE_ID);

    Http.Response answer = http.get(form, HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);

    assertThat(answer.code()).isEqualTo(401);
    assertThat(answer.header(HttpHeaders.WWW_AUTHENTICATE))
        .isEqualTo("Basic realm=\"dons\", charset=\"UTF-8\"");
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(JsonPath.<Integer>read(answer.body(), "$.status")).isEqualTo(401);
    assertThat(answer.body()).doesNotContain("Vélo de ville");
  }

  @Test
  @Req("F-10")
  void returns303ToTheFavoritesAfterAdding() {
    String form = contract.path("favorite-form", TestUsers.CAMILLE_ID, TestListings.OLD_NEWEST_ID);
    String favorite = contract.path("favorite", TestUsers.CAMILLE_ID, TestListings.OLD_NEWEST_ID);
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);

    try {
      Http.Response answer = post(form, authCookie + "; " + open.cookie(), "_csrf", open.token());

      assertThat(answer.code()).isEqualTo(303);
      assertThat(answer.header(HttpHeaders.LOCATION))
          .isEqualTo(http.url(contract.path("favorites", TestUsers.CAMILLE_ID)));
      assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
      assertThat(answer.body()).isEmpty();
      Http.Response stored =
          http.get(
              favorite,
              HttpHeaders.ACCEPT,
              MediaType.APPLICATION_JSON_VALUE,
              HttpHeaders.AUTHORIZATION,
              TestUsers.CAMILLE.basic());
      assertThat(stored.code()).isEqualTo(200);
    } finally {
      http.send(
          HttpMethod.DELETE, favorite, null, HttpHeaders.AUTHORIZATION, TestUsers.CAMILLE.basic());
    }
  }

  @Test
  @Req("F-10")
  void returns303ToTheFavoritesAfterRemoving() {
    String form = contract.path("favorite-form", TestUsers.CAMILLE_ID, TestListings.OLD_SECOND_ID);
    String favorite = contract.path("favorite", TestUsers.CAMILLE_ID, TestListings.OLD_SECOND_ID);
    String authCookie = camille();
    try {
      Http.Response added =
          http.send(
              HttpMethod.PUT,
              favorite,
              null,
              HttpHeaders.ACCEPT,
              MediaType.APPLICATION_JSON_VALUE,
              HttpHeaders.AUTHORIZATION,
              TestUsers.CAMILLE.basic());
      assertThat(added.code()).isEqualTo(201);
      TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);

      Http.Response answer =
          post(form, authCookie + "; " + open.cookie(), "_csrf", open.token(), "action", "delete");

      assertThat(answer.code()).isEqualTo(303);
      assertThat(answer.header(HttpHeaders.LOCATION))
          .isEqualTo(http.url(contract.path("favorites", TestUsers.CAMILLE_ID)));
      assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
      assertThat(answer.body()).isEmpty();
      Http.Response removed =
          http.get(
              favorite,
              HttpHeaders.ACCEPT,
              MediaType.APPLICATION_JSON_VALUE,
              HttpHeaders.AUTHORIZATION,
              TestUsers.CAMILLE.basic());
      assertThat(removed.code()).isEqualTo(404);
    } finally {
      http.send(
          HttpMethod.DELETE, favorite, null, HttpHeaders.AUTHORIZATION, TestUsers.CAMILLE.basic());
    }
  }

  @Test
  @Req("F-10")
  void returns400WhenTheActionIsUnknown() {
    String form = contract.path("favorite-form", TestUsers.CAMILLE_ID, TestListings.BICYCLE_ID);
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);

    Http.Response answer =
        post(form, authCookie + "; " + open.cookie(), "_csrf", open.token(), "action", "keep");
    Http.Response answerForJson =
        http.send(
            HttpMethod.POST,
            form,
            TestUsers.fields("_csrf", open.token(), "action", "keep"),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.COOKIE,
            authCookie + "; " + open.cookie());

    assertRefused(answer, BROWSER_ACCEPT, 400, "Requête incorrecte");
    assertThat(answerForJson.code()).isEqualTo(406);
    assertThat(answerForJson.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    Http.Response stored =
        http.get(
            contract.path("favorite", TestUsers.CAMILLE_ID, TestListings.BICYCLE_ID),
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());
    assertThat(stored.code()).isEqualTo(404);
  }

  @Test
  void returns400WhenActionIsLongerThanItsBound() {
    String form = contract.path("favorite-form", TestUsers.CAMILLE_ID, TestListings.BICYCLE_ID);
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);

    Http.Response answer =
        post(
            form,
            authCookie + "; " + open.cookie(),
            "_csrf",
            open.token(),
            "action",
            "d".repeat(7));

    assertRefused(answer, BROWSER_ACCEPT, 400, "Requête incorrecte");
    Http.Response stored =
        http.get(
            contract.path("favorite", TestUsers.CAMILLE_ID, TestListings.BICYCLE_ID),
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());
    assertThat(stored.code()).isEqualTo(404);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"H-06", "H-13"})
  void returns415AndAddsNothingWhenThePostBodyIsJson(String accept) {
    String form = contract.path("favorite-form", TestUsers.CAMILLE_ID, TestListings.BICYCLE_ID);

    Http.Response refused =
        http.send(
            HttpMethod.POST,
            form,
            "{}",
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(refused.code()).isEqualTo(415);
    assertThat(refused.headerValues(HttpHeaders.ACCEPT))
        .containsExactly(MediaType.APPLICATION_FORM_URLENCODED_VALUE);
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    if (accept.equals(BROWSER_ACCEPT)) {
      assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
      assertThat(refused.body())
          .contains("<h1>Type de média non pris en charge</h1>")
          .doesNotContain("Exception", "<form");
    } else {
      assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
          .isTrue();
      assertThat(JsonPath.<Integer>read(refused.body(), "$.status")).isEqualTo(415);
    }
    Http.Response stored =
        http.get(
            contract.path("favorite", TestUsers.CAMILLE_ID, TestListings.BICYCLE_ID),
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());
    assertThat(stored.code()).isEqualTo(404);
  }

  @Test
  @Req("H-05")
  void returns406AndAddsNothingWhenAcceptIsJson() {
    String form = contract.path("favorite-form", TestUsers.CAMILLE_ID, TestListings.BICYCLE_ID);
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);

    Http.Response answer =
        http.send(
            HttpMethod.POST,
            form,
            TestUsers.fields("_csrf", open.token()),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.COOKIE,
            authCookie + "; " + open.cookie());

    assertThat(answer.code()).isEqualTo(406);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(JsonPath.<Integer>read(answer.body(), "$.status")).isEqualTo(406);
    Http.Response stored =
        http.get(
            contract.path("favorite", TestUsers.CAMILLE_ID, TestListings.BICYCLE_ID),
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());
    assertThat(stored.code()).isEqualTo(404);
  }

  @Test
  @Req({"S-02", "H-13"})
  void returns403WhenTheFormCarriesNoToken() {
    String form = contract.path("favorite-form", TestUsers.CAMILLE_ID, TestListings.BICYCLE_ID);
    String cookie = camille();

    Http.Response refused = post(form, cookie);
    Http.Response refusedForJson =
        http.send(
            HttpMethod.POST,
            form,
            "",
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.COOKIE,
            cookie);

    assertThat(refused.code()).isEqualTo(403);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.body()).contains("<h1>Interdit</h1>").doesNotContain("Exception", "<form");
    assertThat(refusedForJson.code()).isEqualTo(403);
    assertThat(
            refusedForJson.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(JsonPath.<Integer>read(refusedForJson.body(), "$.status")).isEqualTo(403);
    Http.Response stored =
        http.get(
            contract.path("favorite", TestUsers.CAMILLE_ID, TestListings.BICYCLE_ID),
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());
    assertThat(stored.code()).isEqualTo(404);
  }

  /** Sends a form as a browser does. The fields are name and value pairs. */
  private Http.Response post(String path, String cookies, String... fields) {
    return http.send(
        HttpMethod.POST,
        path,
        TestUsers.fields(fields),
        HttpHeaders.CONTENT_TYPE,
        MediaType.APPLICATION_FORM_URLENCODED_VALUE,
        HttpHeaders.ACCEPT,
        BROWSER_ACCEPT,
        HttpHeaders.COOKIE,
        cookies);
  }

  // The server writes the slash of the target percent-encoded.
  private String loginWithRef(String target) {
    return UriComponentsBuilder.fromUriString(http.url(contract.path("login")))
        .queryParam("ref", URLEncoder.encode(target, StandardCharsets.UTF_8))
        .build(true)
        .toUriString();
  }

  private String camille() {
    return TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE));
  }
}
