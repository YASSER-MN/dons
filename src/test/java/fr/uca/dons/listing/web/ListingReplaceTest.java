package fr.uca.dons.listing.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestUsers;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

class ListingReplaceTest extends FunctionalTest {

  private static final ObjectMapper MAPPER = new ObjectMapper();

  private static final String NEW_STATE =
      """
      {"title": "Chaise pliante en hêtre",
       "description": "Une chaise pliante en hêtre, assise refaite.",
       "condition": "very-good",
       "zone": "15",
       "delivery": "shipping",
       "keywords": ["chaise", "hetre"],
       "given": false}
      """;

  /**
   * RFC 9110, section 9.3.4: the answer to a PUT carries no validator unless the stored state is
   * the one sent. Section 8.7: with Content-Location equal to the target, the body is its current
   * representation.
   */
  @Test
  @Req({"F-13", "H-09"})
  void returns200WithTheNewRepresentationAndNoTagWhenIfMatchIsCurrent() {
    Http.Response response = put(edited(), NEW_STATE, HttpHeaders.IF_MATCH, currentTag(edited()));

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_JSON)).isTrue();
    assertThat(response.header(HttpHeaders.CONTENT_LOCATION)).isEqualTo(http.url(edited()));
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(response.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(response.headerValues(HttpHeaders.LAST_MODIFIED)).isEmpty();
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(response.header(HttpHeaders.LINK))
        .contains("<" + http.url(edited()) + ">", "rel=\"alternate\"", "type=\"text/html\"");
    assertTheNewState(response.body());
    Http.Response read = http.get(edited(), HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
    assertThat(read.code()).isEqualTo(200);
    assertTheNewState(read.body());
  }

  /** RFC 9110, section 13.1.1: `*` matches any current representation of the target. */
  @Test
  @Req("H-09")
  void succeedsWhenIfMatchIsAWildcard() {
    Http.Response response =
        put(edited(), withTitle("Chaise pliante, toute version"), HttpHeaders.IF_MATCH, "*");

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CONTENT_LOCATION)).isEqualTo(http.url(edited()));
    assertThat(JsonPath.<String>read(response.body(), "$.title"))
        .isEqualTo("Chaise pliante, toute version");
  }

  @Test
  @Req("H-09")
  void succeedsWhenIfUnmodifiedSinceIsCurrent() {
    String lastModified =
        http.get(edited(), HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
            .header(HttpHeaders.LAST_MODIFIED);

    Http.Response response =
        put(
            edited(),
            withTitle("Chaise pliante, date courante"),
            HttpHeaders.IF_UNMODIFIED_SINCE,
            lastModified);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CONTENT_LOCATION)).isEqualTo(http.url(edited()));
    assertThat(JsonPath.<String>read(response.body(), "$.title"))
        .isEqualTo("Chaise pliante, date courante");
  }

  @Test
  @Req("H-01")
  void leavesTheSameStateWhenThePutIsRepeated() {
    String state = withTitle("Chaise pliante, requête répétée");

    Http.Response first = put(edited(), state, HttpHeaders.IF_MATCH, "*");
    Http.Response second = put(edited(), state, HttpHeaders.IF_MATCH, "*");

    assertThat(first.code()).isEqualTo(200);
    assertThat(second.code()).isEqualTo(200);
    assertThat(JsonPath.<String>read(first.body(), "$.title"))
        .isEqualTo("Chaise pliante, requête répétée");
    assertThat(second.body()).isEqualTo(first.body());
  }

  /** Only the donor gets a 200, and the donor's representation holds the edit templates. */
  @ParameterizedTest
  @NullSource
  @ValueSource(strings = "*/*")
  @Req("T-08")
  void returnsHalFormsWithTheEditTemplatesWhenAcceptIsMissingOrWildcard(String accept) {
    List<String> headers =
        new ArrayList<>(
            List.of(
                HttpHeaders.CONTENT_TYPE,
                MediaType.APPLICATION_JSON_VALUE,
                HttpHeaders.IF_MATCH,
                "*",
                HttpHeaders.AUTHORIZATION,
                TestUsers.CAMILLE.basic()));
    if (accept != null) {
      headers.addAll(List.of(HttpHeaders.ACCEPT, accept));
    }

    Http.Response response =
        http.send(
            HttpMethod.PUT,
            edited(),
            withTitle("Chaise pliante, réponse avec ses formulaires"),
            headers.toArray(String[]::new));

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_FORMS_JSON)).isTrue();
    assertThat(response.header(HttpHeaders.CONTENT_LOCATION)).isEqualTo(http.url(edited()));
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(JsonPath.<String>read(response.body(), "$.title"))
        .isEqualTo("Chaise pliante, réponse avec ses formulaires");
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$._templates"))
        .containsOnlyKeys("default", "delete", "favorite");
  }

  @Test
  @Req("F-13")
  void marksTheListingGiven() {
    String toGive = contract.path("listing", TestListings.TO_GIVE_ID);

    Http.Response response =
        put(
            toGive,
            """
            {"title": "Table basse", "description": "Une table basse en chêne.",
             "condition": "fair", "zone": "43", "delivery": "hand", "keywords": [],
             "given": true}
            """,
            HttpHeaders.IF_MATCH,
            currentTag(toGive));

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CONTENT_LOCATION)).isEqualTo(http.url(toGive));
    assertThat(JsonPath.<Boolean>read(response.body(), "$.given")).isTrue();
    Http.Response read = http.get(toGive, HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
    assertThat(read.code()).isEqualTo(200);
    assertThat(JsonPath.<Boolean>read(read.body(), "$.given")).isTrue();
  }

  /**
   * A template is an action of the current state, and PUT and PATCH answer 409 once it is given.
   */
  @Test
  @Req({"F-13", "T-09"})
  void returnsTheDeleteAndTheFavoriteTemplatesWhenThePutMarksTheListingGiven() {
    String toGive = contract.path("listing", TestListings.HAL_FORMS_TO_GIVE_BY_PUT_ID);

    Http.Response response =
        http.send(
            HttpMethod.PUT,
            toGive,
            """
            {"title": "Tabouret", "description": "Un tabouret de bar en métal.",
             "condition": "good", "zone": "63", "delivery": "hand", "keywords": [],
             "given": true}
            """,
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_FORMS_JSON_VALUE,
            HttpHeaders.IF_MATCH,
            currentTag(toGive),
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_FORMS_JSON)).isTrue();
    assertThat(response.header(HttpHeaders.CONTENT_LOCATION)).isEqualTo(http.url(toGive));
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(JsonPath.<Boolean>read(response.body(), "$.given")).isTrue();
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$._templates"))
        .containsOnlyKeys("default", "favorite");
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$._templates.default"))
        .containsOnly(Map.entry("method", "DELETE"), Map.entry("properties", List.of()));
    assertThat(JsonPath.<String>read(response.body(), "$._templates.favorite.method"))
        .isEqualTo("PUT");
  }

  static Stream<Arguments> brokenRules() {
    return Stream.of(
        arguments("blank title", with("title", "  "), "#/title"),
        arguments("121-character title", with("title", "t".repeat(121)), "#/title"),
        arguments(
            "4001-character description", with("description", "d".repeat(4001)), "#/description"),
        arguments("unknown condition", with("condition", "excellent"), "#/condition"),
        arguments("unknown zone", with("zone", "75"), "#/zone"),
        arguments("unknown delivery", with("delivery", "drone"), "#/delivery"),
        arguments("slug with an upper-case letter", withKeywords("Chaise"), "#/keywords"),
        arguments(
            "11 slugs",
            withKeywords("a", "b", "c", "d", "e", "f", "g", "h", "i", "j", "k"),
            "#/keywords"),
        arguments("duplicate slug", withKeywords("chaise", "chaise"), "#/keywords"),
        arguments("null slug", withKeywords("chaise", null), "#/keywords"),
        arguments("title left out", without("title"), "#/title"),
        arguments("description left out", without("description"), "#/description"),
        arguments("condition left out", without("condition"), "#/condition"),
        arguments("zone left out", without("zone"), "#/zone"),
        arguments("delivery left out", without("delivery"), "#/delivery"),
        arguments("keywords left out", without("keywords"), "#/keywords"),
        arguments("given left out", without("given"), "#/given"));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("brokenRules")
  @Req({"F-02", "H-13"})
  void returns422WithTheMemberOfEachBrokenRule(String name, String body, String pointer) {
    Http.Response refused = put(edited(), body, HttpHeaders.IF_MATCH, currentTag(edited()));

    assertThat(refused.code()).isEqualTo(422);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.CONTENT_LOCATION)).isEmpty();
    assertThat(refused.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(JsonPath.<String>read(refused.body(), "$.title")).isEqualTo("Requête invalide");
    assertThat(JsonPath.<Integer>read(refused.body(), "$.status")).isEqualTo(422);
    assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].pointer"))
        .containsExactly(pointer);
    assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].detail"))
        .allSatisfy(detail -> assertThat(detail).isNotBlank());
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("F-02")
  void returns422WithTheMaxAndTheCodeMembersWhenACodeIsLongerThan20Characters(String accept) {
    String tagBefore = currentTag(edited());

    Http.Response refused =
        http.send(
            HttpMethod.PUT,
            edited(),
            with("condition", "c".repeat(21)),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.IF_MATCH,
            tagBefore,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(refused.code()).isEqualTo(422);
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    if (BROWSER_ACCEPT.equals(accept)) {
      assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
      assertThat(refused.body()).contains("<h1>Contenu non traitable</h1>");
    } else {
      assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
          .isTrue();
      assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].pointer"))
          .containsExactly("#/condition", "#/condition");
      assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].detail"))
          .containsExactly(
              "L'état est l'un des codes new, very-good, good, fair et for-parts.",
              "L'état compte au plus 20 caractères.");
    }
    assertThat(currentTag(edited())).isEqualTo(tagBefore);
  }

  @Test
  @Req("F-02")
  void returns422WhenTitleHoldsLineFeed() {
    String tagBefore = currentTag(edited());

    Http.Response refused =
        put(edited(), with("title", "Chaise\npliante"), HttpHeaders.IF_MATCH, tagBefore);

    assertThat(refused.code()).isEqualTo(422);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.CONTENT_LOCATION)).isEmpty();
    assertThat(refused.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].pointer"))
        .containsExactly("#/title");
    assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].detail"))
        .containsExactly(
            "Le titre tient sur une ligne, sans caractère de contrôle ni caractère invalide.");
    assertThat(currentTag(edited())).isEqualTo(tagBefore);
  }

  @Test
  @Req("F-02")
  void acceptsATitleOf120CharactersAfterTrimming() {
    String title = "t".repeat(120);

    Http.Response response =
        put(edited(), withTitle("  " + title + "  "), HttpHeaders.IF_MATCH, currentTag(edited()));

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CONTENT_LOCATION)).isEqualTo(http.url(edited()));
    assertThat(JsonPath.<String>read(response.body(), "$.title")).isEqualTo(title);
  }

  @Test
  @Req("F-02")
  void storesOneLineFeedForEachBrowserLineBreak() {
    Http.Response response =
        put(
            edited(),
            with("description", "Assise refaite.\r\nVernie en 2020.\r\n\r\nSans défaut."),
            HttpHeaders.IF_MATCH,
            currentTag(edited()));

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CONTENT_LOCATION)).isEqualTo(http.url(edited()));
    assertThat(JsonPath.<String>read(response.body(), "$.description"))
        .isEqualTo("Assise refaite.\nVernie en 2020.\n\nSans défaut.");
  }

  @Test
  @Req("F-02")
  void acceptsAnEmptyKeywordList() {
    Http.Response response =
        put(edited(), withKeywords(), HttpHeaders.IF_MATCH, currentTag(edited()));

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CONTENT_LOCATION)).isEqualTo(http.url(edited()));
    assertThat(JsonPath.<List<String>>read(response.body(), "$.keywords")).isEmpty();
  }

  @Test
  @Req({"T-10", "H-13"})
  void returnsTheMessagesInEnglish() {
    Http.Response refused =
        http.send(
            HttpMethod.PUT,
            edited(),
            with("title", "  "),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT_LANGUAGE,
            "en",
            HttpHeaders.IF_MATCH,
            currentTag(edited()),
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(refused.code()).isEqualTo(422);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(refused.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("en");
    assertThat(JsonPath.<String>read(refused.body(), "$.title")).isEqualTo("Invalid request");
    assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].pointer"))
        .containsExactly("#/title");
    assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].detail"))
        .containsExactly("The title is required.");
  }

  @Test
  @Req("S-09")
  void ignoresTheIdTheVersionTheDonorAndThePublicationDateInTheBody() {
    String bicycle = contract.path("listing", TestListings.BICYCLE_ID);
    String bicycleBefore =
        http.get(bicycle, HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE).body();
    String publishedBefore =
        JsonPath.read(
            http.get(edited(), HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE).body(),
            "$.publishedAt");
    ObjectNode body = valid();
    body.put("id", TestListings.BICYCLE_ID);
    body.put("version", 99);
    body.put("donor", "00000000-0000-4000-8000-000000000000");
    body.put("publishedAt", "2000-01-01T00:00:00Z");
    body.put("title", "Chaise pliante, champs ignorés");

    Http.Response response =
        put(edited(), body.toString(), HttpHeaders.IF_MATCH, currentTag(edited()));

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CONTENT_LOCATION)).isEqualTo(http.url(edited()));
    assertThat(JsonPath.<String>read(response.body(), "$.title"))
        .isEqualTo("Chaise pliante, champs ignorés");
    assertThat(JsonPath.<String>read(response.body(), "$._links.self.href"))
        .isEqualTo(http.url(edited()));
    assertThat(JsonPath.<String>read(response.body(), "$._links.author.href"))
        .isEqualTo(http.url(contract.path("user", TestUsers.CAMILLE_ID)));
    assertThat(JsonPath.<String>read(response.body(), "$.publishedAt")).isEqualTo(publishedBefore);
    assertThat(http.get(bicycle, HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE).body())
        .isEqualTo(bicycleBefore);
  }

  @Test
  @Req("H-05")
  void returns406AndChangesNothingWhenAcceptIsHtml() {
    String titleBefore = currentTitle();

    Http.Response refused =
        http.send(
            HttpMethod.PUT,
            edited(),
            withTitle("Chaise pliante, refusée en HTML"),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            MediaType.TEXT_HTML_VALUE,
            HttpHeaders.IF_MATCH,
            "*",
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(refused.code()).isEqualTo(406);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.CONTENT_LOCATION)).isEmpty();
    assertThat(refused.body()).contains("<h1>Non acceptable</h1>");
    List<String> links = refused.headerValues(HttpHeaders.LINK);
    assertThat(links).hasSize(3);
    for (String type :
        List.of("application/prs.hal-forms+json", "application/hal+json", "application/json")) {
      assertThat(links)
          .anySatisfy(link ->
              assertThat(link)
                  .contains(
                      "<" + http.url(edited()) + ">",
                      "rel=\"alternate\"",
                      "type=\"" + type + "\""));
    }
    assertThat(currentTitle()).isEqualTo(titleBefore);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("H-06")
  void returns415AndChangesNothingWhenTheBodyIsAMergePatch(String accept) {
    String titleBefore = currentTitle();

    Http.Response refused =
        http.send(
            HttpMethod.PUT,
            edited(),
            withTitle("Chaise pliante, envoyée en patch"),
            HttpHeaders.CONTENT_TYPE,
            "application/merge-patch+json",
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.IF_MATCH,
            "*",
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(refused.code()).isEqualTo(415);
    assertThat(refused.headerValues(HttpHeaders.ACCEPT))
        .containsExactly(MediaType.APPLICATION_JSON_VALUE);
    assertThat(refused.headerValues(HttpHeaders.ACCEPT_PATCH)).isEmpty();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.CONTENT_LOCATION)).isEmpty();
    assertThat(refused.headerValues(HttpHeaders.CONTENT_LANGUAGE)).containsExactly("fr");
    if (BROWSER_ACCEPT.equals(accept)) {
      assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
      assertThat(refused.body()).contains("<h1>Type de média non pris en charge</h1>");
    } else {
      assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
          .isTrue();
      assertThat(JsonPath.<Integer>read(refused.body(), "$.status")).isEqualTo(415);
    }
    assertThat(currentTitle()).isEqualTo(titleBefore);
  }

  @Test
  @Req("S-02")
  void acceptsTheAuthCookieWithTheCsrfHeader() {
    String authCookie = TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE));
    TestUsers.OpenForm open =
        TestUsers.openForm(http, contract.path("root"), HttpHeaders.COOKIE, authCookie);

    Http.Response response =
        http.send(
            HttpMethod.PUT,
            edited(),
            withTitle("Chaise pliante, envoyée avec le cookie"),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.IF_MATCH,
            currentTag(edited()),
            HttpHeaders.COOKIE,
            authCookie + "; " + open.cookie(),
            Http.CSRF_HEADER,
            open.token());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CONTENT_LOCATION)).isEqualTo(http.url(edited()));
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(JsonPath.<String>read(response.body(), "$.title"))
        .isEqualTo("Chaise pliante, envoyée avec le cookie");
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("S-02")
  void returns403WhenTheAuthCookieComesWithNoToken(String accept) {
    String titleBefore = currentTitle();
    String authCookie = TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE));

    Http.Response refused =
        http.send(
            HttpMethod.PUT,
            edited(),
            withTitle("Chaise pliante, envoyée sans jeton"),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.IF_MATCH,
            "*",
            HttpHeaders.COOKIE,
            authCookie);

    assertThat(refused.code()).isEqualTo(403);
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.CONTENT_LOCATION)).isEmpty();
    assertThat(refused.headerValues(HttpHeaders.SET_COOKIE))
        .as("a valid cookie is not cleared")
        .noneMatch(cookie -> cookie.startsWith(Http.AUTH_COOKIE));
    if (BROWSER_ACCEPT.equals(accept)) {
      assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
      assertThat(refused.body()).contains("<h1>Interdit</h1>");
    } else {
      assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
          .isTrue();
      assertThat(JsonPath.<Integer>read(refused.body(), "$.status")).isEqualTo(403);
      assertThat(JsonPath.<String>read(refused.body(), "$.title")).isEqualTo("Interdit");
    }
    assertThat(currentTitle()).isEqualTo(titleBefore);
  }

  static Stream<Arguments> badRequestInBothFormats() {
    return Stream.of(
        arguments(
            MediaType.APPLICATION_JSON_VALUE,
            MediaType.APPLICATION_PROBLEM_JSON,
            "\"title\":\"Requête incorrecte\""),
        arguments(BROWSER_ACCEPT, MediaType.TEXT_HTML, "<h1>Requête incorrecte</h1>"));
  }

  @ParameterizedTest(name = "{1}")
  @MethodSource("badRequestInBothFormats")
  @Req("H-13")
  void returns400WhenTheBodyDoesNotParse(String accept, MediaType type, String titleFragment) {
    Http.Response refused =
        http.send(
            HttpMethod.PUT,
            edited(),
            "{\"title\": ",
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.IF_MATCH,
            currentTag(edited()),
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(refused.code()).isEqualTo(400);
    assertThat(refused.contentType().equalsTypeAndSubtype(type)).isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.CONTENT_LOCATION)).isEmpty();
    assertThat(refused.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(refused.body()).contains(titleFragment).doesNotContain("Exception");
  }

  private static String with(String member, String value) {
    return valid().put(member, value).toString();
  }

  private static String withKeywords(String... slugs) {
    ObjectNode body = valid();
    ArrayNode keywords = body.putArray("keywords");
    for (String slug : slugs) {
      keywords.add(slug);
    }
    return body.toString();
  }

  private static String without(String member) {
    ObjectNode body = valid();
    body.remove(member);
    return body.toString();
  }

  private static ObjectNode valid() {
    return (ObjectNode) MAPPER.readTree(withTitle("Chaise pliante"));
  }

  private static String withTitle(String title) {
    return """
    {"title": "%s",
     "description": "Une chaise pliante en bois.",
     "condition": "good",
     "zone": "63",
     "delivery": "hand",
     "keywords": ["chaise"],
     "given": false}
    """
        .formatted(title);
  }

  private static void assertTheNewState(String body) {
    assertThat(JsonPath.<String>read(body, "$.title")).isEqualTo("Chaise pliante en hêtre");
    assertThat(JsonPath.<String>read(body, "$.description"))
        .isEqualTo("Une chaise pliante en hêtre, assise refaite.");
    assertThat(JsonPath.<String>read(body, "$.condition")).isEqualTo("very-good");
    assertThat(JsonPath.<String>read(body, "$.zone")).isEqualTo("15");
    assertThat(JsonPath.<String>read(body, "$.delivery")).isEqualTo("shipping");
    assertThat(JsonPath.<List<String>>read(body, "$.keywords")).containsExactly("chaise", "hetre");
    assertThat(JsonPath.<Boolean>read(body, "$.given")).isFalse();
  }

  private Http.Response put(String path, String body, String precondition, String value) {
    return http.send(
        HttpMethod.PUT,
        path,
        body,
        HttpHeaders.CONTENT_TYPE,
        MediaType.APPLICATION_JSON_VALUE,
        HttpHeaders.ACCEPT,
        MediaType.APPLICATION_JSON_VALUE,
        precondition,
        value,
        HttpHeaders.AUTHORIZATION,
        TestUsers.CAMILLE.basic());
  }

  private String currentTag(String path) {
    Http.Response read =
        http.get(
            path,
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());
    assertThat(read.code()).isEqualTo(200);
    return read.header(HttpHeaders.ETAG);
  }

  private String currentTitle() {
    Http.Response read = http.get(edited(), HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
    assertThat(read.code()).isEqualTo(200);
    return JsonPath.read(read.body(), "$.title");
  }

  private String edited() {
    return contract.path("listing", TestListings.EDITED_ID);
  }
}
