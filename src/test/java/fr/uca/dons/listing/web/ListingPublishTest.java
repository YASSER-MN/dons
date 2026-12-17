package fr.uca.dons.listing.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.PublishedListings;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestUsers;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

class ListingPublishTest extends FunctionalTest {

  private static final ObjectMapper MAPPER = new ObjectMapper();

  private static final Pattern LISTING_ID = Pattern.compile("/([0-9a-f-]{36})$");

  /** RFC 9110, section 8.8.3: a strong entity tag is a quoted string with no `W/` prefix. */
  private static final Pattern STRONG_TAG = Pattern.compile("\"[^\"]+\"");

  private static final String SINGLE_LINE_TITLE =
      "Le titre tient sur une ligne, sans caractère de contrôle ni caractère invalide.";

  private static final String MULTI_LINE_DESCRIPTION =
      "La description ne contient aucun caractère invalide, ni caractère de contrôle autre que la"
          + " tabulation et le retour à la ligne.";

  private final PublishedListings published = new PublishedListings();

  @Test
  @Req({"F-01", "H-02"})
  void returns201WithLocationAndTheNewListing() {
    Http.Response created =
        publish(
            """
            {"title": "Buffet en chêne",
             "description": "Un buffet bas à trois portes.",
             "condition": "good",
             "zone": "63",
             "delivery": "hand",
             "keywords": ["buffet", "chene"]}
            """,
            MediaTypes.HAL_JSON_VALUE);

    assertThat(created.code()).isEqualTo(201);
    String location = published.add(created.header(HttpHeaders.LOCATION));
    assertThat(location).isEqualTo(http.url(contract.path("listing", idOf(location))));
    assertThat(created.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(created.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(created.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(created.header(HttpHeaders.ETAG)).matches(STRONG_TAG);
    assertThat(created.headerValues(HttpHeaders.CONTENT_LOCATION)).isEmpty();
    assertThat(JsonPath.<String>read(created.body(), "$._links.self.href")).isEqualTo(location);
    assertThat(JsonPath.<String>read(created.body(), "$._links.author.href"))
        .isEqualTo(http.url(contract.path("user", TestUsers.CAMILLE_ID)));
    assertTheBuffet(created.body());

    Http.Response stored = http.get(location, HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);

    assertThat(stored.code()).isEqualTo(200);
    assertTheBuffet(stored.body());
  }

  @Test
  @Req({"F-01", "F-05"})
  void findsTheNewListingFirstInTheSearch() {
    Http.Response created =
        publish(
            """
            {"title": "Fauteuil club",
             "description": "Un fauteuil club en cuir, patiné.",
             "condition": "fair",
             "zone": "03",
             "delivery": "shipping",
             "keywords": ["fauteuil"]}
            """,
            MediaType.APPLICATION_JSON_VALUE);
    assertThat(created.code()).isEqualTo(201);
    String location = published.add(created.header(HttpHeaders.LOCATION));

    Http.Response search =
        http.get(contract.path("listings"), HttpHeaders.ACCEPT, MediaTypes.HAL_JSON_VALUE);

    assertThat(search.code()).isEqualTo(200);
    assertThat(search.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(JsonPath.<String>read(search.body(), "$._embedded.item[0]._links.self.href"))
        .isEqualTo(location);
    assertThat(JsonPath.<String>read(search.body(), "$._embedded.item[0].title"))
        .isEqualTo("Fauteuil club");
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
        arguments("slug with an upper-case letter", withKeywords("Commode"), "#/keywords"),
        arguments(
            "11 slugs",
            withKeywords("a", "b", "c", "d", "e", "f", "g", "h", "i", "j", "k"),
            "#/keywords"),
        arguments("duplicate slug", withKeywords("commode", "commode"), "#/keywords"),
        arguments("null slug", withKeywords("commode", null), "#/keywords"),
        arguments("title left out", without("title"), "#/title"),
        arguments("description left out", without("description"), "#/description"),
        arguments("condition left out", without("condition"), "#/condition"),
        arguments("zone left out", without("zone"), "#/zone"),
        arguments("delivery left out", without("delivery"), "#/delivery"),
        arguments("keywords left out", without("keywords"), "#/keywords"));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("brokenRules")
  @Req({"F-01", "H-13"})
  void returns422WithTheMemberOfEachBrokenRule(String name, String body, String pointer) {
    String firstBefore = firstListing();

    Http.Response refused = publish(body, MediaType.APPLICATION_JSON_VALUE);

    assertThat(refused.code()).isEqualTo(422);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(refused.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(refused.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(JsonPath.<String>read(refused.body(), "$.title")).isEqualTo("Requête invalide");
    assertThat(JsonPath.<Integer>read(refused.body(), "$.status")).isEqualTo(422);
    assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].pointer"))
        .containsExactly(pointer);
    assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].detail"))
        .allSatisfy(detail -> assertThat(detail).isNotBlank());
    assertThat(firstListing()).isEqualTo(firstBefore);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("F-02")
  void returns422WithTheMaxAndTheCodeMembersWhenACodeIsLongerThan20Characters(String accept) {
    String firstBefore = firstListing();

    Http.Response refused = publish(with("condition", "c".repeat(21)), accept);

    assertThat(refused.code()).isEqualTo(422);
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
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
    assertThat(firstListing()).isEqualTo(firstBefore);
  }

  @Test
  @Req("F-02")
  void returns422WhenTitleHoldsLineFeed() {
    assertRefusedWithOneRule(with("title", "Commode\nancienne"), "#/title", SINGLE_LINE_TITLE);
  }

  /** RFC 8259, section 8.2: the grammar allows an escaped lone surrogate, and Jackson keeps it. */
  @Test
  @Req("F-02")
  void returns422WhenTitleHoldsLoneSurrogate() {
    assertRefusedWithOneRule(
        """
        {"title": "Commode \\uD800",
         "description": "Une commode à quatre tiroirs.",
         "condition": "good",
         "zone": "63",
         "delivery": "hand",
         "keywords": ["commode"]}
        """,
        "#/title",
        SINGLE_LINE_TITLE);
  }

  @Test
  @Req("F-02")
  void returns422WhenDescriptionHoldsEscapeCharacter() {
    assertRefusedWithOneRule(
        with("description", "Une commode" + Character.toString(0x1B) + " ancienne."),
        "#/description",
        MULTI_LINE_DESCRIPTION);
  }

  @Test
  @Req("F-02")
  void returns422WhenDescriptionHoldsNextLine() {
    assertRefusedWithOneRule(
        with("description", "Une commode" + Character.toString(0x85) + "ancienne."),
        "#/description",
        MULTI_LINE_DESCRIPTION);
  }

  @Test
  @Req("F-02")
  void storesOneLineFeedForEachBrowserLineBreak() {
    Http.Response created =
        publish(
            with("description", "Quatre tiroirs.\r\nUn pied à recoller.\r\n\r\nÀ venir chercher."),
            MediaType.APPLICATION_JSON_VALUE);

    assertThat(created.code()).isEqualTo(201);
    String location = published.add(created.header(HttpHeaders.LOCATION));
    Http.Response read = http.get(location, HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
    assertThat(read.code()).isEqualTo(200);
    assertThat(JsonPath.<String>read(read.body(), "$.description"))
        .isEqualTo("Quatre tiroirs.\nUn pied à recoller.\n\nÀ venir chercher.");
  }

  static Stream<Arguments> serverMembers() {
    return Stream.of(
        arguments("id", MAPPER.getNodeFactory().textNode(TestListings.BICYCLE_ID)),
        arguments("version", MAPPER.getNodeFactory().numberNode(99)),
        arguments("donor", MAPPER.getNodeFactory().textNode(TestUsers.DOMINIQUE_ID)),
        arguments("publishedAt", MAPPER.getNodeFactory().textNode("2000-01-01T00:00:00Z")),
        arguments("given", MAPPER.getNodeFactory().booleanNode(true)));
  }

  /** S-09: the id, the version, the donor, the dates and the state come from the server. */
  @ParameterizedTest(name = "{0}")
  @MethodSource("serverMembers")
  @Req("S-09")
  void ignoresEveryMemberOutsideThePublicationInput(String member, JsonNode value) {
    String bicycle = contract.path("listing", TestListings.BICYCLE_ID);
    String bicycleBefore =
        http.get(bicycle, HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE).body();
    ObjectNode body = valid();
    body.set(member, value);

    Http.Response created = publish(body.toString(), MediaType.APPLICATION_JSON_VALUE);

    assertThat(created.code()).isEqualTo(201);
    String location = published.add(created.header(HttpHeaders.LOCATION));
    assertThat(location).isNotEqualTo(http.url(bicycle));
    assertThat(JsonPath.<String>read(created.body(), "$._links.self.href")).isEqualTo(location);
    assertThat(JsonPath.<String>read(created.body(), "$._links.author.href"))
        .isEqualTo(http.url(contract.path("user", TestUsers.CAMILLE_ID)));
    assertThat(JsonPath.<String>read(created.body(), "$.publishedAt"))
        .isNotEqualTo("2000-01-01T00:00:00Z");
    assertThat(JsonPath.<Boolean>read(created.body(), "$.given")).isFalse();
    Http.Response stored =
        http.get(
            location,
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());
    assertThat(stored.code()).isEqualTo(200);
    assertThat(stored.header(HttpHeaders.ETAG)).isEqualTo(created.header(HttpHeaders.ETAG));
    assertThat(http.get(bicycle, HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE).body())
        .isEqualTo(bicycleBefore);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("H-06")
  void returns415AndCreatesNothingWhenTheBodyIsAForm(String accept) {
    String firstBefore = firstListing();
    String basic = TestUsers.CAMILLE.basic();
    TestUsers.OpenForm open =
        TestUsers.openForm(
            http, contract.path("listing-create-form"), HttpHeaders.AUTHORIZATION, basic);

    Http.Response refused =
        http.send(
            HttpMethod.POST,
            contract.path("listings"),
            TestUsers.fields(
                "_csrf",
                open.token(),
                "title",
                "Commode envoyée en formulaire",
                "description",
                "Une commode à quatre tiroirs.",
                "condition",
                "good",
                "zone",
                "63",
                "delivery",
                "hand",
                "keywords",
                "commode"),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.COOKIE,
            open.cookie(),
            HttpHeaders.AUTHORIZATION,
            basic);

    assertThat(refused.code()).isEqualTo(415);
    assertThat(refused.headerValues(HttpHeaders.ACCEPT))
        .containsExactly(MediaType.APPLICATION_JSON_VALUE);
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(refused.headerValues(HttpHeaders.ETAG)).isEmpty();
    if (BROWSER_ACCEPT.equals(accept)) {
      assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
      assertThat(refused.body()).contains("<h1>Type de média non pris en charge</h1>");
    } else {
      assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
          .isTrue();
      assertThat(JsonPath.<Integer>read(refused.body(), "$.status")).isEqualTo(415);
    }
    assertThat(refused.body()).doesNotContain("Commode envoyée en formulaire");
    assertThat(firstListing()).isEqualTo(firstBefore);
  }

  @Test
  @Req("H-05")
  void returns406AndCreatesNothingWhenAcceptIsHtml() {
    String firstBefore = firstListing();

    Http.Response refused = publish(valid().toString(), MediaType.TEXT_HTML_VALUE);

    assertThat(refused.code()).isEqualTo(406);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(refused.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(refused.body()).contains("<h1>Non acceptable</h1>");
    List<String> links = refused.headerValues(HttpHeaders.LINK);
    assertThat(links).hasSize(3);
    for (String type :
        List.of("application/prs.hal-forms+json", "application/hal+json", "application/json")) {
      assertThat(links)
          .anySatisfy(link ->
              assertThat(link)
                  .contains(
                      "<" + http.url(contract.path("listings")) + ">",
                      "rel=\"alternate\"",
                      "type=\"" + type + "\""));
    }
    assertThat(firstListing()).isEqualTo(firstBefore);
  }

  @Test
  @Req("H-09")
  void acceptsTheTagOfThe201AsIfMatchOfAnEdit() {
    Http.Response created = publish(valid().toString(), MediaType.APPLICATION_JSON_VALUE);
    assertThat(created.code()).isEqualTo(201);
    String location = published.add(created.header(HttpHeaders.LOCATION));
    ObjectNode edit = valid().put("title", "Commode repeinte").put("given", false);

    Http.Response edited =
        http.send(
            HttpMethod.PUT,
            location,
            edit.toString(),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.IF_MATCH,
            created.header(HttpHeaders.ETAG),
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(edited.code()).isEqualTo(200);
    assertThat(edited.header(HttpHeaders.CONTENT_LOCATION)).isEqualTo(location);
    assertThat(edited.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(edited.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(JsonPath.<String>read(edited.body(), "$.title")).isEqualTo("Commode repeinte");
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"H-12", "H-13"})
  void returns401WithNoCredentials(String accept) {
    String firstBefore = firstListing();

    Http.Response refused =
        http.send(
            HttpMethod.POST,
            contract.path("listings"),
            valid().toString(),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            accept);

    assertThat(refused.code()).isEqualTo(401);
    assertThat(refused.header(HttpHeaders.WWW_AUTHENTICATE))
        .isEqualTo("Basic realm=\"dons\", charset=\"UTF-8\"");
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(refused.headerValues(HttpHeaders.ETAG)).isEmpty();
    if (BROWSER_ACCEPT.equals(accept)) {
      assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
      assertThat(refused.body()).contains("<h1>Authentification requise</h1>");
    } else {
      assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
          .isTrue();
      assertThat(JsonPath.<Integer>read(refused.body(), "$.status")).isEqualTo(401);
      assertThat(JsonPath.<String>read(refused.body(), "$.title"))
          .isEqualTo("Authentification requise");
    }
    assertThat(firstListing()).isEqualTo(firstBefore);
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
    String firstBefore = firstListing();

    Http.Response refused = publish("{\"title\": ", accept);

    assertThat(refused.code()).isEqualTo(400);
    assertThat(refused.contentType().equalsTypeAndSubtype(type)).isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(refused.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(refused.body()).contains(titleFragment).doesNotContain("Exception");
    assertThat(firstListing()).isEqualTo(firstBefore);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("S-02")
  void returns403WhenTheAuthCookieComesWithNoToken(String accept) {
    String firstBefore = firstListing();
    String authCookie = TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE));

    Http.Response refused =
        http.send(
            HttpMethod.POST,
            contract.path("listings"),
            valid().toString(),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.COOKIE,
            authCookie);

    assertThat(refused.code()).isEqualTo(403);
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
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
    assertThat(firstListing()).isEqualTo(firstBefore);
  }

  @AfterEach
  void deleteThePublishedListings() {
    published.deleteAll(http, TestUsers.CAMILLE);
  }

  private static void assertTheBuffet(String body) {
    assertThat(JsonPath.<String>read(body, "$.title")).isEqualTo("Buffet en chêne");
    assertThat(JsonPath.<String>read(body, "$.description"))
        .isEqualTo("Un buffet bas à trois portes.");
    assertThat(JsonPath.<String>read(body, "$.condition")).isEqualTo("good");
    assertThat(JsonPath.<String>read(body, "$.zone")).isEqualTo("63");
    assertThat(JsonPath.<String>read(body, "$.delivery")).isEqualTo("hand");
    assertThat(JsonPath.<List<String>>read(body, "$.keywords")).containsExactly("buffet", "chene");
    assertThat(JsonPath.<Boolean>read(body, "$.given")).isFalse();
  }

  /** Publishes the body as a JSON client and expects a 422 with one broken rule, in French. */
  private void assertRefusedWithOneRule(String body, String pointer, String detail) {
    String firstBefore = firstListing();

    Http.Response refused = publish(body, MediaType.APPLICATION_JSON_VALUE);

    assertThat(refused.code()).isEqualTo(422);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(refused.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].pointer"))
        .containsExactly(pointer);
    assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].detail"))
        .containsExactly(detail);
    assertThat(firstListing()).isEqualTo(firstBefore);
  }

  /** The URL of the first listing of the search: a new listing would take its place. */
  private String firstListing() {
    Http.Response search =
        http.get(contract.path("listings"), HttpHeaders.ACCEPT, MediaTypes.HAL_JSON_VALUE);
    assertThat(search.code()).isEqualTo(200);
    return JsonPath.read(search.body(), "$._embedded.item[0]._links.self.href");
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

  /** A valid publication: each broken rule changes one member of it. */
  private static ObjectNode valid() {
    return (ObjectNode)
        MAPPER.readTree(
            """
            {"title": "Commode",
             "description": "Une commode à quatre tiroirs.",
             "condition": "good",
             "zone": "63",
             "delivery": "hand",
             "keywords": ["commode"]}
            """);
  }

  /** The last segment of the URL of a listing. */
  private static String idOf(String location) {
    Matcher id = LISTING_ID.matcher(location);
    assertThat(id.find()).as("the id at the end of " + location).isTrue();
    return id.group(1);
  }

  /** Publishes as Camille with HTTP Basic, a JSON body and one acceptable type. */
  private Http.Response publish(String body, String accept) {
    return http.send(
        HttpMethod.POST,
        contract.path("listings"),
        body,
        HttpHeaders.CONTENT_TYPE,
        MediaType.APPLICATION_JSON_VALUE,
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.AUTHORIZATION,
        TestUsers.CAMILLE.basic());
  }
}
