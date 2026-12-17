package fr.uca.dons.listing.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.PublishedListings;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestUsers;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponentsBuilder;

class ListingCreateFormTest extends FunctionalTest {

  private static final Pattern FORM = Pattern.compile("<form .*?</form>", Pattern.DOTALL);
  private static final Pattern LISTING_ID = Pattern.compile("/([0-9a-f-]{36})$");
  private static final String TOO_LONG_TITLE = "t".repeat(121);
  private static final String NO_MATCH = "<p>Aucune annonce ne correspond à cette recherche.</p>";

  private final PublishedListings published = new PublishedListings();

  @Test
  @Req({"F-01", "S-02"})
  void returnsTheFormWithNoStoreAndACsrfToken() {
    String form = contract.path("listing-create-form");

    Http.Response page =
        http.get(form, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, camille());

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(page.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(page.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(page.body())
        .contains("<html lang=\"fr\">", "<h1>Publier une annonce</h1>")
        .containsOnlyOnce("<h1>");
    List<String> forms = forms(page.body());
    assertThat(forms).hasSize(1);
    String create = forms.getFirst();
    assertThat(create)
        .startsWith("<form method=\"post\" action=\"" + http.url(form) + "\">")
        .contains(
            "<label for=\"title\">Titre</label>",
            "<input id=\"title\" name=\"title\" value=\"\" maxlength=\"120\" required>",
            "<label for=\"description\">Description</label>",
            "<textarea id=\"description\" name=\"description\" maxlength=\"4000\""
                + " required></textarea>",
            "<label for=\"condition\">État</label>",
            "<select id=\"condition\" name=\"condition\" required>\n"
                + "<option value=\"new\">Neuf</option>\n"
                + "<option value=\"very-good\">Très bon état</option>\n"
                + "<option value=\"good\">Bon état</option>\n"
                + "<option value=\"fair\">État correct</option>\n"
                + "<option value=\"for-parts\">Pour pièces</option>\n"
                + "</select>",
            "<label for=\"zone\">Zone</label>",
            "<select id=\"zone\" name=\"zone\" required>\n"
                + "<option value=\"03\">Allier (03)</option>\n"
                + "<option value=\"15\">Cantal (15)</option>\n"
                + "<option value=\"43\">Haute-Loire (43)</option>\n"
                + "<option value=\"63\">Puy-de-Dôme (63)</option>\n"
                + "</select>",
            "<label for=\"delivery\">Mode de remise</label>",
            "<select id=\"delivery\" name=\"delivery\" required>\n"
                + "<option value=\"hand\">Remise en main propre uniquement</option>\n"
                + "<option value=\"shipping\">Envoi possible</option>\n"
                + "</select>",
            "<label for=\"keywords\">Mots-clés</label>",
            "<input id=\"keywords\" name=\"keywords\" value=\"\">",
            "<button type=\"submit\">Publier</button>")
        .doesNotContain("name=\"version\"", "name=\"given\"", "name=\"action\"");
    Matcher field = TestUsers.CSRF_FIELD.matcher(create);
    assertThat(field.find()).as("the hidden CSRF field").isTrue();
    assertThat(field.group(1)).isNotBlank();
  }

  @Test
  @Req({"F-01", "H-02", "H-03"})
  void returns303ToTheNewListingWhenTheFormIsValid() {
    String form = contract.path("listing-create-form");
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);

    Http.Response answer =
        post(
            form,
            authCookie + "; " + open.cookie(),
            "_csrf",
            open.token(),
            "title",
            "Armoire en merisier",
            "description",
            "Une armoire à deux portes, à démonter.",
            "condition",
            "very-good",
            "zone",
            "15",
            "delivery",
            "shipping",
            "keywords",
            "armoire, merisier");

    assertThat(answer.code()).isEqualTo(303);
    String location = published.add(answer.header(HttpHeaders.LOCATION));
    assertThat(location).isEqualTo(http.url(contract.path("listing", idOf(location))));
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.body()).isEmpty();

    Http.Response page = http.get(location, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.body())
        .contains(
            "<h1>Armoire en merisier</h1>",
            "<p>Une armoire à deux portes, à démonter.</p>",
            "<dd>Très bon état</dd>",
            "<dd>Cantal (15)</dd>",
            "<dd>Envoi possible</dd>",
            "<dd><ul>\n<li>armoire</li>\n<li>merisier</li>\n</ul></dd>")
        .doesNotContain("Cet objet a déjà été donné.");
  }

  @Test
  @Req("F-02")
  void returns303WhenTheTitleAndTheDescriptionAreAtTheirLimitAfterTrimming() {
    String form = contract.path("listing-create-form");
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);
    String title = "t".repeat(120);
    String description = "d".repeat(4000);

    Http.Response answer =
        post(
            form,
            authCookie + "; " + open.cookie(),
            "_csrf",
            open.token(),
            "title",
            "  " + title + "  ",
            "description",
            "\n" + description + "\n",
            "condition",
            "good",
            "zone",
            "15",
            "delivery",
            "hand",
            "keywords",
            "");

    assertThat(answer.code()).isEqualTo(303);
    String location = published.add(answer.header(HttpHeaders.LOCATION));
    assertThat(location).isEqualTo(http.url(contract.path("listing", idOf(location))));
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.body()).isEmpty();

    Http.Response page = http.get(location, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.body()).contains("<h1>" + title + "</h1>", "<p>" + description + "</p>");
  }

  /** HTML Standard, form submission: a browser sends CRLF, and {@code maxlength} counts LF. */
  @Test
  @Req("F-02")
  void acceptsADescriptionOfTheMaximumLengthWithBrowserLineBreaks() {
    String form = contract.path("listing-create-form");
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);
    String firstLine = "d".repeat(1999);
    String secondLine = "e".repeat(2000);

    Http.Response answer =
        post(
            form,
            authCookie + "; " + open.cookie(),
            "_csrf",
            open.token(),
            "title",
            "Deux lignes",
            "description",
            firstLine + "\r\n" + secondLine,
            "condition",
            "good",
            "zone",
            "15",
            "delivery",
            "hand",
            "keywords",
            "");

    assertThat(answer.code()).isEqualTo(303);
    String location = published.add(answer.header(HttpHeaders.LOCATION));
    assertThat(location).isEqualTo(http.url(contract.path("listing", idOf(location))));
    assertThat(answer.body()).isEmpty();

    Http.Response page = http.get(location, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.body()).contains("<p>" + firstLine + "\n" + secondLine + "</p>");
  }

  @Test
  @Req("H-03")
  void returns422WithTheFormItsValuesAndItsMessages() {
    String form = contract.path("listing-create-form");
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);

    Http.Response answer =
        post(form, authCookie + "; " + open.cookie(), invalidFields(open.token()));

    assertThat(answer.code()).isEqualTo(422);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(answer.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(answer.body())
        .contains(
            "<h1>Publier une annonce</h1>",
            "<ul role=\"alert\">\n"
                + "<li>Le titre compte au plus 120 caractères.</li>\n"
                + "<li>La liste compte au plus 10 mots-clés distincts, chacun de 1 à 30 caractères"
                + " parmi les minuscules de a à z, les chiffres et le tiret.</li>\n"
                + "</ul>",
            "<input id=\"title\" name=\"title\" value=\"" + TOO_LONG_TITLE + "\"",
            " required>Un guéridon en noyer, refusé.</textarea>",
            "<option value=\"fair\" selected>État correct</option>",
            "<option value=\"43\" selected>Haute-Loire (43)</option>",
            "<option value=\"shipping\" selected>Envoi possible</option>",
            "<input id=\"keywords\" name=\"keywords\" value=\"Gueridon!\">");
    Matcher field = TestUsers.CSRF_FIELD.matcher(forms(answer.body()).getFirst());
    assertThat(field.find()).as("the hidden CSRF field").isTrue();
    assertThat(searchFor("guéridon").body()).contains(NO_MATCH);
  }

  @Test
  @Req("H-03")
  void returns422WhenTheKeywordTextIsLongerThan318Characters() {
    String form = contract.path("listing-create-form");
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);

    Http.Response answer =
        post(
            form,
            authCookie + "; " + open.cookie(),
            "_csrf",
            open.token(),
            "title",
            "Pouf en velours",
            "description",
            "Un pouf rond, housse lavable.",
            "condition",
            "good",
            "zone",
            "63",
            "delivery",
            "hand",
            "keywords",
            "pouf" + " ".repeat(311) + "velours");

    assertThat(answer.code()).isEqualTo(422);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(answer.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(answer.body())
        .contains(
            "<h1>Publier une annonce</h1>",
            "<ul role=\"alert\">\n"
                + "<li>Le texte des mots-clés compte au plus 318 caractères.</li>\n"
                + "</ul>",
            "<input id=\"title\" name=\"title\" value=\"Pouf en velours\"");
    assertThat(searchFor("pouf").body()).contains(NO_MATCH);
  }

  @Test
  @Req("F-02")
  void returns422WithMessageWhenTitleHoldsLineFeed() {
    String form = contract.path("listing-create-form");
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);

    Http.Response answer =
        post(
            form,
            authCookie + "; " + open.cookie(),
            "_csrf",
            open.token(),
            "title",
            "Vaisselier\nen chêne",
            "description",
            "Un vaisselier en chêne massif.",
            "condition",
            "good",
            "zone",
            "63",
            "delivery",
            "hand",
            "keywords",
            "vaisselier");

    assertThat(answer.code()).isEqualTo(422);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(answer.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(answer.body())
        .contains(
            "<h1>Publier une annonce</h1>",
            "<ul role=\"alert\">\n"
                + "<li>Le titre tient sur une ligne, sans caractère de contrôle ni caractère"
                + " invalide.</li>\n"
                + "</ul>");
    assertThat(searchFor("vaisselier").body()).contains(NO_MATCH);
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "condition|L&#39;état compte au plus 20 caractères.",
        "zone|La zone compte au plus 20 caractères.",
        "delivery|Le mode de remise compte au plus 20 caractères."
      })
  @Req("F-02")
  void returns422WithTheMaxMessageWhenACodeIsLongerThan20Characters(String code, String message) {
    String form = contract.path("listing-create-form");
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);
    Map<String, String> fields = new LinkedHashMap<>();
    fields.put("_csrf", open.token());
    fields.put("title", "Banquette en rotin");
    fields.put("description", "Une banquette en rotin, coussins inclus.");
    fields.put("condition", "good");
    fields.put("zone", "63");
    fields.put("delivery", "hand");
    fields.put("keywords", "banquette");
    fields.put(code, "c".repeat(21));

    Http.Response answer =
        post(
            form,
            authCookie + "; " + open.cookie(),
            fields.entrySet().stream()
                .flatMap(field -> Stream.of(field.getKey(), field.getValue()))
                .toArray(String[]::new));

    assertThat(answer.code()).isEqualTo(422);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(answer.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(answer.body()).contains("<ul role=\"alert\">\n<li>" + message + "</li>\n</ul>");
    assertThat(searchFor("banquette").body()).contains(NO_MATCH);
  }

  @ParameterizedTest
  @ValueSource(strings = {"GET", "HEAD"})
  @Req("H-12")
  void returns303ToTheLoginPageForAnAnonymousBrowser(String method) {
    String form = contract.path("listing-create-form");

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
  @Req({"H-12", "H-13"})
  void returns401ForAnAnonymousApiClient() {
    String form = contract.path("listing-create-form");

    Http.Response answer = http.get(form, HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);

    assertThat(answer.code()).isEqualTo(401);
    assertThat(answer.header(HttpHeaders.WWW_AUTHENTICATE))
        .isEqualTo("Basic realm=\"dons\", charset=\"UTF-8\"");
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(answer.headerValues(HttpHeaders.SET_COOKIE)).isEmpty();
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(JsonPath.<Integer>read(answer.body(), "$.status")).isEqualTo(401);
  }

  @Test
  @Req({"H-03", "T-10"})
  void returnsTheFormAndItsMessagesInEnglish() {
    String form = contract.path("listing-create-form");
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);

    Http.Response answer =
        http.send(
            HttpMethod.POST,
            form,
            TestUsers.fields(invalidFields(open.token())),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.ACCEPT_LANGUAGE,
            "en",
            HttpHeaders.COOKIE,
            authCookie + "; " + open.cookie());

    assertThat(answer.code()).isEqualTo(422);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(answer.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("en");
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.body())
        .contains(
            "<html lang=\"en\">",
            "<h1>Publish a listing</h1>",
            "<ul role=\"alert\">\n"
                + "<li>The title has at most 120 characters.</li>\n"
                + "<li>The list has at most 10 distinct keywords, each of 1 to 30 characters"
                + " among the lower-case letters a to z, the digits and the hyphen.</li>\n"
                + "</ul>",
            "<button type=\"submit\">Publish</button>");
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"S-02", "H-13"})
  void returns403WhenTheFormCarriesNoToken(String accept) {
    String form = contract.path("listing-create-form");
    String body =
        TestUsers.fields(
            "title",
            "Banquette postée sans jeton",
            "description",
            "Une banquette en velours.",
            "condition",
            "good",
            "zone",
            "63",
            "delivery",
            "hand",
            "keywords",
            "banquette");

    Http.Response refused =
        http.send(
            HttpMethod.POST,
            form,
            body,
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.COOKIE,
            camille());

    assertThat(refused.code()).isEqualTo(403);
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    if (accept.equals(BROWSER_ACCEPT)) {
      assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
      assertThat(refused.body()).contains("<h1>Interdit</h1>").doesNotContain("Exception", "<form");
    } else {
      assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
          .isTrue();
      assertThat(JsonPath.<Integer>read(refused.body(), "$.status")).isEqualTo(403);
    }
    assertThat(searchFor("banquette").body()).contains(NO_MATCH);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"H-06", "H-13"})
  void returns415AndCreatesNothingWhenThePostBodyIsJson(String accept) {
    String form = contract.path("listing-create-form");

    Http.Response refused =
        http.send(
            HttpMethod.POST,
            form,
            """
            {"title": "Vaisselier envoyé en JSON", "description": "Un vaisselier en chêne.",
             "condition": "good", "zone": "63", "delivery": "hand", "keywords": "vaisselier"}
            """,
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
          .doesNotContain("Exception", "<form", "Vaisselier envoyé en JSON");
    } else {
      assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
          .isTrue();
      assertThat(JsonPath.<Integer>read(refused.body(), "$.status")).isEqualTo(415);
      assertThat(refused.body()).doesNotContain("Vaisselier envoyé en JSON");
    }
    assertThat(searchFor("vaisselier").body()).contains(NO_MATCH);
  }

  @Test
  @Req("H-05")
  void returns406AndCreatesNothingWhenAcceptIsJson() {
    String form = contract.path("listing-create-form");
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);

    Http.Response refused =
        http.send(
            HttpMethod.POST,
            form,
            TestUsers.fields(
                "_csrf",
                open.token(),
                "title",
                "Bahut demandé en JSON",
                "description",
                "Un bahut en pin à deux portes.",
                "condition",
                "good",
                "zone",
                "15",
                "delivery",
                "shipping",
                "keywords",
                "bahut"),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.COOKIE,
            authCookie + "; " + open.cookie());

    assertThat(refused.code()).isEqualTo(406);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(refused.headerValues(HttpHeaders.LINK))
        .singleElement()
        .asString()
        .contains("<" + http.url(form) + ">", "rel=\"alternate\"", "type=\"text/html\"");
    assertThat(JsonPath.<Integer>read(refused.body(), "$.status")).isEqualTo(406);
    assertThat(refused.body()).doesNotContain("Bahut demandé en JSON");
    assertThat(searchFor("bahut").body()).contains(NO_MATCH);
  }

  @Test
  @Req("S-03")
  void escapesTheTitleInTheForm() {
    String form = contract.path("listing-create-form");
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);

    Http.Response answer =
        post(
            form,
            authCookie + "; " + open.cookie(),
            "_csrf",
            open.token(),
            "title",
            "Table <script>alert(1)</script> & chaises",
            "description",
            "Une table et <b>quatre</b> chaises.",
            "condition",
            "good",
            "zone",
            "63",
            "delivery",
            "hand",
            "keywords",
            "Table!");

    assertThat(answer.code()).isEqualTo(422);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(answer.body())
        .contains(
            "<input id=\"title\" name=\"title\""
                + " value=\"Table &lt;script&gt;alert(1)&lt;/script&gt; &amp; chaises\"")
        .contains("required>Une table et &lt;b&gt;quatre&lt;/b&gt; chaises.</textarea>")
        .doesNotContain("<script", "<b>");
  }

  @AfterEach
  void deleteThePublishedListings() {
    published.deleteAll(http, TestUsers.CAMILLE);
  }

  /** A form with a title that is too long and a keyword that is not a slug. */
  private static String[] invalidFields(String token) {
    return new String[] {
      "_csrf",
      token,
      "title",
      TOO_LONG_TITLE,
      "description",
      "Un guéridon en noyer, refusé.",
      "condition",
      "fair",
      "zone",
      "43",
      "delivery",
      "shipping",
      "keywords",
      "Gueridon!"
    };
  }

  /** The search page of a text, which shows no listing when none was published with it. */
  private Http.Response searchFor(String text) {
    return http.get(
        UriComponentsBuilder.fromPath(contract.path("listings"))
            .queryParam("q", text)
            .toUriString(),
        HttpHeaders.ACCEPT,
        BROWSER_ACCEPT);
  }

  /** The last segment of the URL of a listing. */
  private static String idOf(String location) {
    Matcher id = LISTING_ID.matcher(location);
    assertThat(id.find()).as("the id at the end of " + location).isTrue();
    return id.group(1);
  }

  private String camille() {
    return TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE));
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

  private static List<String> forms(String body) {
    return FORM.matcher(body).results().map(MatchResult::group).toList();
  }
}
