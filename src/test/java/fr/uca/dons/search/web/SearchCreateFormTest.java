package fr.uca.dons.search.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Refusals;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestSearches;
import fr.uca.dons.support.TestUsers;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponentsBuilder;

class SearchCreateFormTest extends FunctionalTest {

  private static final Pattern FORM = Pattern.compile("<form .*?</form>", Pattern.DOTALL);

  /** A search that a test saved through the form, deleted after the test by its owner. */
  private record Saved(TestUsers.Account owner, String location) {}

  private final List<Saved> saved = new ArrayList<>();

  @AfterEach
  void deleteSavedSearches() {
    saved.forEach(search ->
        TestSearches.delete(http, search.owner(), URI.create(search.location()).getPath()));
  }

  @Test
  @Req("F-06")
  void fillsFieldsFromQuery() {
    String form = contract.path("search-create-form", TestUsers.CAMILLE_ID);
    String filled =
        UriComponentsBuilder.fromPath(form)
            .queryParam("q", "vélo")
            .queryParam("zone", "63")
            .queryParam("keyword", "velo", "enfant")
            .queryParam("condition", "good")
            .queryParam("delivery", "shipping")
            .build()
            .toUriString();

    Http.Response page =
        http.get(filled, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, camille());

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(page.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(page.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(page.body())
        .contains("<html lang=\"fr\">", "<h1>Enregistrer une recherche</h1>")
        .containsOnlyOnce("<h1>");
    Matcher found = FORM.matcher(page.body());
    assertThat(found.find()).as("the form").isTrue();
    String create = found.group();
    assertThat(create)
        .startsWith("<form method=\"post\" action=\"" + http.url(form) + "\">")
        .contains(
            "<label for=\"text\">Texte</label>",
            "<input id=\"text\" name=\"text\" value=\"vélo\" maxlength=\"100\">",
            "<label for=\"zone\">Zone</label>",
            "<select id=\"zone\" name=\"zone\">\n"
                + "<option value=\"\">Toutes</option>\n"
                + "<option value=\"03\">Allier (03)</option>\n"
                + "<option value=\"15\">Cantal (15)</option>\n"
                + "<option value=\"43\">Haute-Loire (43)</option>\n"
                + "<option value=\"63\" selected>Puy-de-Dôme (63)</option>\n"
                + "</select>",
            "<label for=\"condition\">État</label>",
            "<select id=\"condition\" name=\"condition\">\n"
                + "<option value=\"\">Toutes</option>\n"
                + "<option value=\"new\">Neuf</option>\n"
                + "<option value=\"very-good\">Très bon état</option>\n"
                + "<option value=\"good\" selected>Bon état</option>\n"
                + "<option value=\"fair\">État correct</option>\n"
                + "<option value=\"for-parts\">Pour pièces</option>\n"
                + "</select>",
            "<label for=\"delivery\">Mode de remise</label>",
            "<select id=\"delivery\" name=\"delivery\">\n"
                + "<option value=\"\">Toutes</option>\n"
                + "<option value=\"hand\">Remise en main propre uniquement</option>\n"
                + "<option value=\"shipping\" selected>Envoi possible</option>\n"
                + "</select>",
            "<label for=\"keywords\">Mots-clés</label>",
            "<input id=\"keywords\" name=\"keywords\" value=\"velo enfant\">",
            "<input type=\"checkbox\" id=\"notifies\" name=\"notifies\" value=\"true\" checked>",
            "<label for=\"notifies\">Notifications</label>",
            "<button type=\"submit\">Enregistrer</button>");
    Matcher field = TestUsers.CSRF_FIELD.matcher(create);
    assertThat(field.find()).as("the hidden CSRF field").isTrue();
    assertThat(field.group(1)).isNotBlank();
  }

  /** The form has no JSON representation, so a JSON reader gets 406 before the query is read. */
  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        BROWSER_ACCEPT + "| 400 | text/html",
        "application/json | 406 | application/problem+json"
      })
  @Req("H-13")
  void returns400WhenQueryZoneIsUnknown(String accept, int status, String mediaType) {
    String form = contract.path("search-create-form", TestUsers.CAMILLE_ID);
    String unknownZone =
        UriComponentsBuilder.fromPath(form).queryParam("zone", "99").build().toUriString();

    Http.Response refused =
        http.get(unknownZone, HttpHeaders.ACCEPT, accept, HttpHeaders.COOKIE, camille());

    assertThat(refused.code()).isEqualTo(status);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.parseMediaType(mediaType)))
        .isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    if (status == 400) {
      assertThat(refused.body())
          .contains("<h1>Requête incorrecte</h1>")
          .doesNotContain("<form", "Exception");
    } else {
      assertThat(JsonPath.<Integer>read(refused.body(), "$.status")).isEqualTo(406);
    }
  }

  /** A saved search holds no page, so the form reads no cursor, malformed or not. */
  @ParameterizedTest
  @ValueSource(strings = {"after", "before"})
  void ignoresCursorOfQuery(String cursor) {
    String form = contract.path("search-create-form", TestUsers.CAMILLE_ID);
    String withCursor =
        UriComponentsBuilder.fromPath(form)
            .queryParam("zone", "63")
            .queryParam(cursor, "forged")
            .build()
            .toUriString();

    Http.Response page =
        http.get(withCursor, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, camille());

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(page.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(page.body())
        .contains(
            "<h1>Enregistrer une recherche</h1>",
            "<option value=\"63\" selected>Puy-de-Dôme (63)</option>")
        .doesNotContain("forged");
  }

  /** The search goes to a user registered for this test, so no other test reads it. */
  @Test
  @Req({"F-06", "H-02", "H-03"})
  void returns303ToSearchWhenSaved() {
    TestUsers.Registered owner = TestUsers.register(http, contract, "formsaver");
    String authCookie = TestUsers.authCookie(TestUsers.login(http, contract, owner.account()));
    String form = contract.path("search-create-form", owner.id());
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);

    Http.Response answer =
        post(
            form,
            authCookie + "; " + open.cookie(),
            "_csrf",
            open.token(),
            "text",
            " Armoire ",
            "zone",
            "15",
            "condition",
            "",
            "delivery",
            "shipping",
            "keywords",
            "armoire, merisier",
            "notifies",
            "true");

    assertThat(answer.code()).isEqualTo(303);
    saved.add(new Saved(owner.account(), answer.header(HttpHeaders.LOCATION)));
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.body()).isEmpty();

    Http.Response list =
        http.get(
            contract.path("searches", owner.id()),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            owner.account().basic());

    assertThat(list.code()).isEqualTo(200);
    assertThat(JsonPath.<List<String>>read(list.body(), "$._embedded.item[*]._links.self.href"))
        .containsExactly(answer.header(HttpHeaders.LOCATION));
    assertThat(JsonPath.<List<String>>read(list.body(), "$._embedded.item[*].text"))
        .containsExactly("Armoire");
    assertThat(JsonPath.<List<String>>read(list.body(), "$._embedded.item[*].zone"))
        .containsExactly("15");
    List<String> conditions = JsonPath.read(list.body(), "$._embedded.item[*].condition");
    assertThat(conditions).containsExactly((String) null);
    assertThat(JsonPath.<List<String>>read(list.body(), "$._embedded.item[*].delivery"))
        .containsExactly("shipping");
    assertThat(JsonPath.<List<List<String>>>read(list.body(), "$._embedded.item[*].keywords"))
        .containsExactly(List.of("armoire", "merisier"));
    assertThat(JsonPath.<List<Boolean>>read(list.body(), "$._embedded.item[*].notify"))
        .containsExactly(true);
  }

  @Test
  @Req("H-03")
  void returns422WithMessageWhenZoneIsUnknown() {
    TestUsers.Registered owner = TestUsers.register(http, contract, "formzone");
    String authCookie = TestUsers.authCookie(TestUsers.login(http, contract, owner.account()));
    String form = contract.path("search-create-form", owner.id());
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);

    Http.Response answer =
        post(
            form,
            authCookie + "; " + open.cookie(),
            "_csrf",
            open.token(),
            "text",
            "Commode",
            "zone",
            "99",
            "keywords",
            "commode",
            "notifies",
            "true");

    assertThat(answer.code()).isEqualTo(422);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(answer.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(answer.body())
        .contains(
            "<h1>Enregistrer une recherche</h1>",
            "<ul role=\"alert\">\n"
                + "<li>La zone est l&#39;un des codes 03, 15, 43 et 63.</li>\n"
                + "</ul>",
            "<input id=\"text\" name=\"text\" value=\"Commode\" maxlength=\"100\">",
            "<input id=\"keywords\" name=\"keywords\" value=\"commode\">",
            "<input type=\"checkbox\" id=\"notifies\" name=\"notifies\" value=\"true\" checked>")
        .doesNotContain(" selected>");
    Matcher field = TestUsers.CSRF_FIELD.matcher(answer.body());
    assertThat(field.find()).as("the hidden CSRF field").isTrue();
    assertThat(textsOf(owner)).isEmpty();
  }

  /** The API counts the stripped text against its bound, so the form does too. */
  @Test
  @Req({"F-06", "H-03"})
  void returns303WhenTextFitsItsBoundOnceStripped() {
    TestUsers.Registered owner = TestUsers.register(http, contract, "formstrip");
    String authCookie = TestUsers.authCookie(TestUsers.login(http, contract, owner.account()));
    String form = contract.path("search-create-form", owner.id());
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);

    Http.Response answer =
        post(
            form,
            authCookie + "; " + open.cookie(),
            "_csrf",
            open.token(),
            "text",
            "a".repeat(100) + " ");

    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.headerValues(HttpHeaders.LOCATION)).hasSize(1);
    saved.add(new Saved(owner.account(), answer.header(HttpHeaders.LOCATION)));
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.body()).isEmpty();
    assertThat(textsOf(owner)).containsExactly("a".repeat(100));
  }

  @Test
  @Req("H-05")
  void returns406AndSavesNothingWhenAcceptIsJson() {
    TestUsers.Registered owner = TestUsers.register(http, contract, "formaccept");
    String authCookie = TestUsers.authCookie(TestUsers.login(http, contract, owner.account()));
    String form = contract.path("search-create-form", owner.id());
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);

    Http.Response answer =
        http.send(
            HttpMethod.POST,
            form,
            TestUsers.fields("_csrf", open.token(), "text", "Buffet", "notifies", "true"),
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
    assertThat(answer.headerValues(HttpHeaders.LINK))
        .singleElement()
        .asString()
        .contains("<" + http.url(form) + ">", "rel=\"alternate\"", "type=\"text/html\"");
    assertThat(JsonPath.<Integer>read(answer.body(), "$.status")).isEqualTo(406);
    assertThat(textsOf(owner)).isEmpty();
  }

  /**
   * Only the twin checks a zone code, so the unknown zone shows that the twin is not validated: the
   * keyword text over its limit is never split.
   */
  @Test
  @Req("H-03")
  void returns422WithOnlySizeMessageWhenKeywordTextIsTooLong() {
    TestUsers.Registered owner = TestUsers.register(http, contract, "formlong");
    String authCookie = TestUsers.authCookie(TestUsers.login(http, contract, owner.account()));
    String form = contract.path("search-create-form", owner.id());
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);

    Http.Response answer =
        post(
            form,
            authCookie + "; " + open.cookie(),
            "_csrf",
            open.token(),
            "text",
            "Bahut",
            "zone",
            "99",
            "keywords",
            "b".repeat(319));

    assertThat(answer.code()).isEqualTo(422);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(answer.body())
        .contains(
            "<ul role=\"alert\">\n"
                + "<li>Le texte des mots-clés compte au plus 318 caractères.</li>\n"
                + "</ul>");
    assertThat(textsOf(owner)).isEmpty();
  }

  @Test
  @Req("H-12")
  void returns303ToLoginWhenBrowserHasNoCredentials() {
    TestUsers.Registered owner = TestUsers.register(http, contract, "formanon");
    String form = contract.path("search-create-form", owner.id());
    TestUsers.OpenForm open = TestUsers.openLoginForm(http, contract);

    Http.Response answer = post(form, open.cookie(), "_csrf", open.token(), "text", "Buffet");

    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.header(HttpHeaders.LOCATION)).isEqualTo(loginWithRef(form));
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.headerValues(HttpHeaders.WWW_AUTHENTICATE)).isEmpty();
    assertThat(answer.headerValues(HttpHeaders.SET_COOKIE)).isEmpty();
    assertThat(answer.body()).isEmpty();
    assertThat(textsOf(owner)).isEmpty();
  }

  @Test
  @Req({"H-11", "H-12"})
  void returns404WhenUserIsAnother() {
    TestUsers.Registered owner = TestUsers.register(http, contract, "formother");
    String form = contract.path("search-create-form", owner.id());
    String authCookie = camille();
    TestUsers.OpenForm open =
        TestUsers.openForm(
            http,
            contract.path("search-create-form", TestUsers.CAMILLE_ID),
            HttpHeaders.COOKIE,
            authCookie);
    String cookies = authCookie + "; " + open.cookie();

    Http.Response page =
        http.get(form, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, cookies);
    Http.Response missing = post(form, cookies, "_csrf", open.token(), "text", "Buffet");
    // Only the validation refuses this zone: a 404 shows that the owner check runs first.
    Http.Response invalid =
        post(form, cookies, "_csrf", open.token(), "text", "Buffet", "zone", "99");
    Http.Response missingForJson =
        http.send(
            HttpMethod.POST,
            form,
            TestUsers.fields("_csrf", open.token(), "text", "Buffet"),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.COOKIE,
            cookies);

    Refusals.assertRefused(page, BROWSER_ACCEPT, 404, "Non trouvé");
    assertThat(page.body()).doesNotContain("<form");
    Refusals.assertRefused(missing, BROWSER_ACCEPT, 404, "Non trouvé");
    assertThat(missing.body()).doesNotContain("<form");
    Refusals.assertRefused(invalid, BROWSER_ACCEPT, 404, "Non trouvé");
    assertThat(invalid.body()).doesNotContain("<form");
    assertThat(missingForJson.code()).isEqualTo(406);
    assertThat(
            missingForJson.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(textsOf(owner)).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"H-06", "H-13"})
  void returns415AndSavesNothingWhenMediaTypeIsWrong(String accept) {
    TestUsers.Registered owner = TestUsers.register(http, contract, "formjson");

    Http.Response refused =
        http.send(
            HttpMethod.POST,
            contract.path("search-create-form", owner.id()),
            "{\"text\":\"Buffet\"}",
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.AUTHORIZATION,
            owner.account().basic());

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
    assertThat(textsOf(owner)).isEmpty();
  }

  /**
   * The texts of the saved searches of a user, read through the API. HAL leaves out an empty {@code
   * _embedded}, and a deep scan reads that as no item.
   */
  private List<String> textsOf(TestUsers.Registered owner) {
    Http.Response list =
        http.get(
            contract.path("searches", owner.id()),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            owner.account().basic());
    assertThat(list.code()).isEqualTo(200);
    return JsonPath.read(list.body(), "$..item[*].text");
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
