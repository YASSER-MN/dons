package fr.uca.dons.listing.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestUsers;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponentsBuilder;

class ListingFormTest extends FunctionalTest {

  private static final Pattern FORM = Pattern.compile("<form .*?</form>", Pattern.DOTALL);
  private static final Pattern VERSION_FIELD =
      Pattern.compile("<input type=\"hidden\" name=\"version\" value=\"([^\"]*)\">");
  private static final String TOO_LONG_TITLE = "t".repeat(121);

  @Test
  @Req({"F-13", "S-02", "H-07"})
  void returnsTheFormWithNoStoreTheCsrfFieldTheVersionAndTheCurrentValues() {
    String form = contract.path("listing-edit-form", TestListings.BICYCLE_ID);

    Http.Response page =
        http.get(form, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, camille());

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(page.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(page.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(page.body())
        .contains("<html lang=\"fr\">", "<h1>Modifier l&#39;annonce</h1>")
        .containsOnlyOnce("<h1>");
    String edit = forms(page.body()).getFirst();
    assertThat(edit)
        .startsWith("<form method=\"post\" action=\"" + http.url(form) + "\">")
        .containsOnlyOnce("<input type=\"hidden\" name=\"version\" value=\"0\">")
        .contains(
            "<label for=\"title\">Titre</label>",
            "<input id=\"title\" name=\"title\" value=\"Vélo de ville\"",
            "<label for=\"description\">Description</label>",
            "<textarea id=\"description\" name=\"description\"",
            ">Un vélo de ville à trois vitesses, pneus neufs.</textarea>",
            "<label for=\"condition\">État</label>",
            "<select id=\"condition\" name=\"condition\" required>\n"
                + "<option value=\"new\">Neuf</option>\n"
                + "<option value=\"very-good\">Très bon état</option>\n"
                + "<option value=\"good\" selected>Bon état</option>\n"
                + "<option value=\"fair\">État correct</option>\n"
                + "<option value=\"for-parts\">Pour pièces</option>\n"
                + "</select>",
            "<label for=\"zone\">Zone</label>",
            "<select id=\"zone\" name=\"zone\" required>\n"
                + "<option value=\"03\">Allier (03)</option>\n"
                + "<option value=\"15\">Cantal (15)</option>\n"
                + "<option value=\"43\">Haute-Loire (43)</option>\n"
                + "<option value=\"63\" selected>Puy-de-Dôme (63)</option>\n"
                + "</select>",
            "<label for=\"delivery\">Mode de remise</label>",
            "<select id=\"delivery\" name=\"delivery\" required>\n"
                + "<option value=\"hand\" selected>Remise en main propre uniquement</option>\n"
                + "<option value=\"shipping\">Envoi possible</option>\n"
                + "</select>",
            "<label for=\"keywords\">Mots-clés</label>",
            "<input id=\"keywords\" name=\"keywords\" value=\"velo cadre-acier ville\">",
            "<input type=\"hidden\" name=\"_given\" value=\"on\">",
            "<input id=\"given\" name=\"given\" type=\"checkbox\" value=\"true\">",
            "<label for=\"given\">Cet objet a été donné</label>",
            "<button type=\"submit\">Enregistrer</button>");

    Matcher field = TestUsers.CSRF_FIELD.matcher(edit);
    assertThat(field.find()).as("the hidden CSRF field").isTrue();
    assertThat(field.group(1)).isNotBlank();
  }

  @Test
  @Req({"F-02", "F-13"})
  void limitsTheTitleAndTheDescriptionWithTheLimitsOfTheInput() {
    String form = contract.path("listing-edit-form", TestListings.BICYCLE_ID);

    Http.Response page =
        http.get(form, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, camille());

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.body())
        .containsOnlyOnce(
            "<input id=\"title\" name=\"title\" value=\"Vélo de ville\" maxlength=\"120\""
                + " required>")
        .containsOnlyOnce(
            "<textarea id=\"description\" name=\"description\" maxlength=\"4000\" required>");
  }

  @Test
  @Req("F-13")
  void holdsTheDeleteFormWithItsActionField() {
    String form = contract.path("listing-edit-form", TestListings.BICYCLE_ID);

    Http.Response page =
        http.get(form, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, camille());

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    List<String> forms = forms(page.body());
    assertThat(forms).hasSize(2);
    String delete = forms.get(1);
    assertThat(delete)
        .startsWith("<form method=\"post\" action=\"" + http.url(form) + "\">")
        .containsOnlyOnce("<input type=\"hidden\" name=\"version\" value=\"0\">")
        .containsOnlyOnce("<input type=\"hidden\" name=\"action\" value=\"delete\">")
        .contains("<button type=\"submit\">Supprimer l&#39;annonce</button>")
        .doesNotContain("name=\"title\"");
    Matcher field = TestUsers.CSRF_FIELD.matcher(delete);
    assertThat(field.find()).as("the hidden CSRF field").isTrue();
    assertThat(field.group(1)).isNotBlank();
  }

  @Test
  @Req("F-13")
  void holdsOnlyTheDeleteFormForAGivenListing() {
    String form = contract.path("listing-edit-form", TestListings.LAMP_ID);

    Http.Response page =
        http.get(form, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, camille());

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    List<String> forms = forms(page.body());
    assertThat(forms).hasSize(1);
    assertThat(forms.getFirst())
        .startsWith("<form method=\"post\" action=\"" + http.url(form) + "\">")
        .containsOnlyOnce("<input type=\"hidden\" name=\"version\" value=\"1\">")
        .containsOnlyOnce("<input type=\"hidden\" name=\"action\" value=\"delete\">")
        .contains("<button type=\"submit\">Supprimer l&#39;annonce</button>");
    assertThat(page.body()).doesNotContain("name=\"title\"", "name=\"given\"");
  }

  @Test
  @Req({"F-13", "H-03"})
  void returns303ToTheListingWhenTheFormIsValid() {
    String form = contract.path("listing-edit-form", TestListings.EDITED_ID);
    String listing = contract.path("listing", TestListings.EDITED_ID);
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);

    Http.Response answer =
        post(
            form,
            authCookie + "; " + open.cookie(),
            "_csrf",
            open.token(),
            "version",
            version(open.page()),
            "title",
            "Chaise pliante en hêtre",
            "description",
            "Une chaise pliante en hêtre, vernie.",
            "condition",
            "very-good",
            "zone",
            "43",
            "delivery",
            "shipping",
            "keywords",
            "chaise hetre",
            "_given",
            "on");

    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.header(HttpHeaders.LOCATION)).isEqualTo(http.url(listing));
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.body()).isEmpty();

    Http.Response page = http.get(listing, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.body())
        .contains(
            "<h1>Chaise pliante en hêtre</h1>",
            "<p>Une chaise pliante en hêtre, vernie.</p>",
            "<dd>Très bon état</dd>",
            "<dd>Haute-Loire (43)</dd>",
            "<dd>Envoi possible</dd>",
            "<li>chaise</li>\n<li>hetre</li>")
        .doesNotContain("Cet objet a déjà été donné.");
  }

  @Test
  @Req("F-02")
  void returns303WhenTheTitleAndTheDescriptionAreAtTheirLimitAfterTrimming() {
    String form = contract.path("listing-edit-form", TestListings.EDITED_ID);
    String listing = contract.path("listing", TestListings.EDITED_ID);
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
            "version",
            version(open.page()),
            "title",
            "  " + title + "  ",
            "description",
            "\n" + description + "\n",
            "condition",
            "good",
            "zone",
            "63",
            "delivery",
            "hand",
            "keywords",
            "",
            "_given",
            "on");

    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.header(HttpHeaders.LOCATION)).isEqualTo(http.url(listing));
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.body()).isEmpty();

    Http.Response page = http.get(listing, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.body()).contains("<h1>" + title + "</h1>", "<p>" + description + "</p>");
  }

  /** HTML Standard, form submission: a browser sends CRLF, and {@code maxlength} counts LF. */
  @Test
  @Req("F-02")
  void acceptsADescriptionOfTheMaximumLengthWithBrowserLineBreaks() {
    String form = contract.path("listing-edit-form", TestListings.EDITED_ID);
    String listing = contract.path("listing", TestListings.EDITED_ID);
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
            "version",
            version(open.page()),
            "title",
            "Deux lignes",
            "description",
            firstLine + "\r\n" + secondLine,
            "condition",
            "good",
            "zone",
            "63",
            "delivery",
            "hand",
            "keywords",
            "",
            "_given",
            "on");

    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.header(HttpHeaders.LOCATION)).isEqualTo(http.url(listing));
    assertThat(answer.body()).isEmpty();

    Http.Response page = http.get(listing, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.body()).contains("<p>" + firstLine + "\n" + secondLine + "</p>");
  }

  @Test
  @Req("F-13")
  void splitsTheKeywordsOnSpacesAndCommasAndIgnoresEmptyParts() {
    String form = contract.path("listing-edit-form", TestListings.EDITED_ID);
    String listing = contract.path("listing", TestListings.EDITED_ID);
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);

    Http.Response answer =
        post(
            form,
            authCookie + "; " + open.cookie(),
            "_csrf",
            open.token(),
            "version",
            version(open.page()),
            "title",
            "Chaise pliante",
            "description",
            "Une chaise pliante en bois.",
            "condition",
            "good",
            "zone",
            "63",
            "delivery",
            "hand",
            "keywords",
            " chaise, pliante,,bois  hetre ,",
            "_given",
            "on");

    assertThat(answer.code()).isEqualTo(303);
    Http.Response page = http.get(listing, HttpHeaders.ACCEPT, BROWSER_ACCEPT);
    assertThat(page.code()).isEqualTo(200);
    assertThat(page.body())
        .contains(
            "<dd><ul>\n"
                + "<li>chaise</li>\n"
                + "<li>pliante</li>\n"
                + "<li>bois</li>\n"
                + "<li>hetre</li>\n"
                + "</ul></dd>");
  }

  @Test
  @Req("F-13")
  void marksTheListingGivenWithTheCheckbox() {
    String form = contract.path("listing-edit-form", TestListings.FORM_TO_GIVE_ID);
    String listing = contract.path("listing", TestListings.FORM_TO_GIVE_ID);
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);

    Http.Response answer =
        post(
            form,
            authCookie + "; " + open.cookie(),
            "_csrf",
            open.token(),
            "version",
            version(open.page()),
            "title",
            "Lampadaire",
            "description",
            "Un lampadaire sur pied, ampoule fournie.",
            "condition",
            "good",
            "zone",
            "63",
            "delivery",
            "hand",
            "keywords",
            "",
            "given",
            "true",
            "_given",
            "on");

    assertThat(answer.code()).isEqualTo(303);
    Http.Response page = http.get(listing, HttpHeaders.ACCEPT, BROWSER_ACCEPT);
    assertThat(page.code()).isEqualTo(200);
    assertThat(page.body()).contains("<p>Cet objet a déjà été donné.</p>");
  }

  @Test
  @Req("H-03")
  void returns422WithTheFormItsValuesAndItsMessages() {
    String form = contract.path("listing-edit-form", TestListings.EDITED_ID);
    String listing = contract.path("listing", TestListings.EDITED_ID);
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);
    String version = version(open.page());

    Http.Response answer =
        post(form, authCookie + "; " + open.cookie(), invalidFields(open.token(), version));

    assertThat(answer.code()).isEqualTo(422);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(answer.body())
        .contains(
            "<ul role=\"alert\">\n"
                + "<li>Le titre compte au plus 120 caractères.</li>\n"
                + "<li>La liste compte au plus 10 mots-clés distincts, chacun de 1 à 30 caractères"
                + " parmi les minuscules de a à z, les chiffres et le tiret.</li>\n"
                + "</ul>",
            "<input type=\"hidden\" name=\"version\" value=\"" + version + "\">",
            "<input id=\"title\" name=\"title\" value=\"" + TOO_LONG_TITLE + "\"",
            " required>Une chaise pliante, à revoir.</textarea>",
            "<option value=\"fair\" selected>État correct</option>",
            "<option value=\"15\" selected>Cantal (15)</option>",
            "<option value=\"shipping\" selected>Envoi possible</option>",
            "<input id=\"keywords\" name=\"keywords\" value=\"Chaise!\">",
            "<input id=\"given\" name=\"given\" type=\"checkbox\" value=\"true\" checked>");
    Matcher field = TestUsers.CSRF_FIELD.matcher(forms(answer.body()).getFirst());
    assertThat(field.find()).as("the hidden CSRF field").isTrue();
    assertThat(http.get(listing, HttpHeaders.ACCEPT, BROWSER_ACCEPT).body())
        .doesNotContain("Une chaise pliante, à revoir.");
  }

  @Test
  @Req("H-03")
  void returns422WhenTheKeywordTextIsLongerThan318Characters() {
    String form = contract.path("listing-edit-form", TestListings.EDITED_ID);
    String listing = contract.path("listing", TestListings.EDITED_ID);
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);

    Http.Response answer =
        post(
            form,
            authCookie + "; " + open.cookie(),
            "_csrf",
            open.token(),
            "version",
            version(open.page()),
            "title",
            "Chaise longue",
            "description",
            "Une chaise longue, toile neuve.",
            "condition",
            "good",
            "zone",
            "63",
            "delivery",
            "hand",
            "keywords",
            "chaise" + " ".repeat(309) + "longue",
            "_given",
            "on");

    assertThat(answer.code()).isEqualTo(422);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(answer.body())
        .contains(
            "<ul role=\"alert\">\n"
                + "<li>Le texte des mots-clés compte au plus 318 caractères.</li>\n"
                + "</ul>",
            "<input id=\"title\" name=\"title\" value=\"Chaise longue\"");
    assertThat(http.get(listing, HttpHeaders.ACCEPT, BROWSER_ACCEPT).body())
        .doesNotContain("Une chaise longue, toile neuve.");
  }

  @Test
  @Req({"H-03", "T-10"})
  void returnsTheFormAndItsMessagesInEnglish() {
    String form = contract.path("listing-edit-form", TestListings.EDITED_ID);
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);

    Http.Response answer =
        http.send(
            HttpMethod.POST,
            form,
            TestUsers.fields(invalidFields(open.token(), version(open.page()))),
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
    assertThat(answer.body())
        .contains(
            "<html lang=\"en\">",
            "<h1>Edit the listing</h1>",
            "<ul role=\"alert\">\n"
                + "<li>The title has at most 120 characters.</li>\n"
                + "<li>The list has at most 10 distinct keywords, each of 1 to 30 characters"
                + " among the lower-case letters a to z, the digits and the hyphen.</li>\n"
                + "</ul>");
  }

  @Test
  @Req({"F-02", "T-10"})
  void returns422WithEnglishMessageWhenDescriptionHoldsNextLine() {
    String form = contract.path("listing-edit-form", TestListings.EDITED_ID);
    String listing = contract.path("listing", TestListings.EDITED_ID);
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);

    Http.Response answer =
        http.send(
            HttpMethod.POST,
            form,
            TestUsers.fields(
                "_csrf",
                open.token(),
                "version",
                version(open.page()),
                "title",
                "Chaise de bistrot",
                "description",
                "Une chaise de bistrot" + Character.toString(0x85) + "cannée.",
                "condition",
                "good",
                "zone",
                "63",
                "delivery",
                "hand",
                "keywords",
                "chaise",
                "_given",
                "on"),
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
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("en");
    assertThat(answer.body())
        .contains(
            "<h1>Edit the listing</h1>",
            "<ul role=\"alert\">\n"
                + "<li>The description holds no invalid character, and no control character"
                + " other than tab and line break.</li>\n"
                + "</ul>");
    assertThat(http.get(listing, HttpHeaders.ACCEPT, BROWSER_ACCEPT).body())
        .doesNotContain("Chaise de bistrot");
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "title|Le titre est obligatoire.",
        "description|La description est obligatoire.",
        "condition|L&#39;état est obligatoire.",
        "zone|La zone est obligatoire.",
        "delivery|Le mode de remise est obligatoire.",
        "keywords|La liste des mots-clés est obligatoire, et elle peut être vide.",
        "_given|Il faut indiquer si l&#39;objet a été donné."
      })
  @Req({"H-03", "H-13"})
  void returns422WithTheMessageOfTheFieldWhenAFieldIsMissing(String missing, String message) {
    String form = contract.path("listing-edit-form", TestListings.EDITED_ID);
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);
    Map<String, String> fields = new LinkedHashMap<>();
    fields.put("_csrf", open.token());
    fields.put("version", version(open.page()));
    fields.put("title", "Chaise pliante");
    fields.put("description", "Une chaise pliante en bois.");
    fields.put("condition", "good");
    fields.put("zone", "63");
    fields.put("delivery", "hand");
    fields.put("keywords", "chaise");
    fields.put("_given", "on");
    fields.remove(missing);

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
    assertThat(answer.body())
        .contains("<ul role=\"alert\">\n<li>" + message + "</li>\n</ul>")
        .containsOnlyOnce("<button type=\"submit\">Enregistrer</button>");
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
    String form = contract.path("listing-edit-form", TestListings.EDITED_ID);
    String listing = contract.path("listing", TestListings.EDITED_ID);
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);
    Map<String, String> fields = new LinkedHashMap<>();
    fields.put("_csrf", open.token());
    fields.put("version", version(open.page()));
    fields.put("title", "Chaise basse");
    fields.put("description", "Une chaise basse, assise en paille.");
    fields.put("condition", "good");
    fields.put("zone", "63");
    fields.put("delivery", "hand");
    fields.put("keywords", "chaise");
    fields.put("_given", "on");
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
    assertThat(answer.body()).contains("<ul role=\"alert\">\n<li>" + message + "</li>\n</ul>");
    assertThat(http.get(listing, HttpHeaders.ACCEPT, BROWSER_ACCEPT).body())
        .doesNotContain("Une chaise basse, assise en paille.");
  }

  @Test
  @Req("H-09")
  void returns409WithTheSubmittedValuesAndTheCurrentVersionWhenTheVersionIsOld() {
    String form = contract.path("listing-edit-form", TestListings.EDITED_ID);
    String listing = contract.path("listing", TestListings.EDITED_ID);
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);
    String cookies = authCookie + "; " + open.cookie();
    String oldVersion = version(open.page());
    Http.Response edit =
        post(
            form,
            cookies,
            "_csrf",
            open.token(),
            "version",
            oldVersion,
            "title",
            "Chaise pliante",
            "description",
            "Une chaise pliante en bois.",
            "condition",
            "good",
            "zone",
            "63",
            "delivery",
            "hand",
            "keywords",
            "chaise",
            "_given",
            "on");
    assertThat(edit.code()).isEqualTo(303);

    Http.Response answer =
        post(
            form,
            cookies,
            "_csrf",
            open.token(),
            "version",
            oldVersion,
            "title",
            "Chaise à repeindre",
            "description",
            "Une chaise pliante, peinture écaillée.",
            "condition",
            "fair",
            "zone",
            "15",
            "delivery",
            "shipping",
            "keywords",
            "chaise peinture",
            "_given",
            "on");

    assertThat(answer.code()).isEqualTo(409);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(answer.body())
        .contains(
            "<ul role=\"alert\">\n"
                + "<li>Cette annonce a changé depuis l&#39;ouverture du formulaire. Vérifiez vos"
                + " valeurs, puis enregistrez de nouveau.</li>\n"
                + "</ul>",
            "<input id=\"title\" name=\"title\" value=\"Chaise à repeindre\"",
            " required>Une chaise pliante, peinture écaillée.</textarea>",
            "<option value=\"fair\" selected>État correct</option>",
            "<option value=\"15\" selected>Cantal (15)</option>",
            "<option value=\"shipping\" selected>Envoi possible</option>",
            "<input id=\"keywords\" name=\"keywords\" value=\"chaise peinture\">");
    String edited = forms(answer.body()).getFirst();
    assertThat(TestUsers.CSRF_FIELD.matcher(edited).find()).as("the hidden CSRF field").isTrue();
    String currentVersion =
        version(
            http.get(form, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, authCookie)
                .body());
    assertThat(version(edited)).isEqualTo(currentVersion).isNotEqualTo(oldVersion);
    assertThat(http.get(listing, HttpHeaders.ACCEPT, BROWSER_ACCEPT).body())
        .contains("<h1>Chaise pliante</h1>")
        .doesNotContain("Chaise à repeindre");
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"", "abc"})
  @Req("H-13")
  void returns400WhenTheVersionIsMissingOrNotANumber(String version) {
    String form = contract.path("listing-edit-form", TestListings.EDITED_ID);
    String listing = contract.path("listing", TestListings.EDITED_ID);
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);
    Map<String, String> fields = new LinkedHashMap<>();
    fields.put("_csrf", open.token());
    if (version != null) {
      fields.put("version", version);
    }
    fields.put("title", "Chaise sans version");
    fields.put("description", "Une chaise pliante en bois.");
    fields.put("condition", "good");
    fields.put("zone", "63");
    fields.put("delivery", "hand");
    fields.put("keywords", "chaise");
    fields.put("_given", "on");

    Http.Response refused =
        post(
            form,
            authCookie + "; " + open.cookie(),
            fields.entrySet().stream()
                .flatMap(field -> Stream.of(field.getKey(), field.getValue()))
                .toArray(String[]::new));

    assertThat(refused.code()).isEqualTo(400);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(refused.body())
        .contains("<h1>Requête incorrecte</h1>")
        .doesNotContain("Exception", "<form");
    assertThat(http.get(listing, HttpHeaders.ACCEPT, BROWSER_ACCEPT).body())
        .doesNotContain("Chaise sans version");
  }

  @Test
  @Req("F-13")
  void returns409WithTheDeleteFormWhenTheListingIsGiven() {
    String form = contract.path("listing-edit-form", TestListings.LAMP_ID);
    String listing = contract.path("listing", TestListings.LAMP_ID);
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);

    Http.Response answer =
        post(
            form,
            authCookie + "; " + open.cookie(),
            "_csrf",
            open.token(),
            "version",
            version(open.page()),
            "title",
            "Lampe repeinte",
            "description",
            "Une lampe de bureau articulée, repeinte en vert.",
            "condition",
            "good",
            "zone",
            "03",
            "delivery",
            "shipping",
            "keywords",
            "lampe",
            "_given",
            "on");

    assertThat(answer.code()).isEqualTo(409);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(answer.body())
        .contains(
            "<h1>Modifier l&#39;annonce</h1>",
            "<ul role=\"alert\">\n"
                + "<li>Cet objet a déjà été donné. L&#39;annonce ne peut plus être modifiée,"
                + " seulement supprimée.</li>\n"
                + "</ul>")
        .doesNotContain("name=\"title\"", "name=\"given\"", "Lampe repeinte");
    List<String> forms = forms(answer.body());
    assertThat(forms).hasSize(1);
    assertThat(forms.getFirst())
        .startsWith("<form method=\"post\" action=\"" + http.url(form) + "\">")
        .containsOnlyOnce("<input type=\"hidden\" name=\"version\" value=\"1\">")
        .containsOnlyOnce("<input type=\"hidden\" name=\"action\" value=\"delete\">");
    assertThat(TestUsers.CSRF_FIELD.matcher(forms.getFirst()).find())
        .as("the hidden CSRF field")
        .isTrue();
    assertThat(http.get(listing, HttpHeaders.ACCEPT, BROWSER_ACCEPT).body())
        .contains("<h1>Lampe de bureau</h1>")
        .doesNotContain("Lampe repeinte");
  }

  @Test
  @Req({"F-13", "H-11"})
  void returns303ToTheRootAndDeletesTheListingWhenActionIsDelete() {
    String form = contract.path("listing-edit-form", TestListings.FORM_TO_DELETE_ID);
    String listing = contract.path("listing", TestListings.FORM_TO_DELETE_ID);
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);

    Http.Response answer =
        post(
            form,
            authCookie + "; " + open.cookie(),
            "_csrf",
            open.token(),
            "version",
            version(open.page()),
            "action",
            "delete");

    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.header(HttpHeaders.LOCATION)).isEqualTo(http.url(contract.path("root")));
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.body()).isEmpty();
    Http.Response page = http.get(listing, HttpHeaders.ACCEPT, BROWSER_ACCEPT);
    assertThat(page.code()).isEqualTo(410);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    Http.Response representation =
        http.get(listing, HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
    assertThat(representation.code()).isEqualTo(410);
    assertThat(
            representation.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
  }

  @Test
  @Req({"F-13", "H-09"})
  void returns409WhenTheDeleteFormHasAnOldVersion() {
    String form = contract.path("listing-edit-form", TestListings.EDITED_ID);
    String listing = contract.path("listing", TestListings.EDITED_ID);
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);
    String cookies = authCookie + "; " + open.cookie();
    String oldVersion = version(open.page());
    Http.Response edit =
        post(
            form,
            cookies,
            "_csrf",
            open.token(),
            "version",
            oldVersion,
            "title",
            "Chaise pliante",
            "description",
            "Une chaise pliante en bois.",
            "condition",
            "good",
            "zone",
            "63",
            "delivery",
            "hand",
            "keywords",
            "chaise",
            "_given",
            "on");
    assertThat(edit.code()).isEqualTo(303);

    Http.Response answer =
        post(form, cookies, "_csrf", open.token(), "version", oldVersion, "action", "delete");

    assertThat(answer.code()).isEqualTo(409);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(answer.body())
        .contains(
            "<ul role=\"alert\">\n"
                + "<li>Cette annonce a changé depuis l&#39;ouverture du formulaire. Relisez-la"
                + " avant de la supprimer.</li>\n"
                + "</ul>",
            "<input id=\"title\" name=\"title\" value=\"Chaise pliante\"");
    List<String> forms = forms(answer.body());
    assertThat(forms).hasSize(2);
    String currentVersion =
        version(
            http.get(form, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, authCookie)
                .body());
    assertThat(currentVersion).isNotEqualTo(oldVersion);
    assertThat(forms.get(1))
        .containsOnlyOnce(
            "<input type=\"hidden\" name=\"version\" value=\"" + currentVersion + "\">")
        .containsOnlyOnce("<input type=\"hidden\" name=\"action\" value=\"delete\">");
    assertThat(TestUsers.CSRF_FIELD.matcher(forms.get(1)).find())
        .as("the hidden CSRF field")
        .isTrue();
    Http.Response page = http.get(listing, HttpHeaders.ACCEPT, BROWSER_ACCEPT);
    assertThat(page.code()).isEqualTo(200);
    assertThat(page.body()).contains("<h1>Chaise pliante</h1>");
  }

  @ParameterizedTest
  @ValueSource(strings = {"publish", "", "DELETE"})
  @Req("H-13")
  void returns400WhenActionIsUnknown(String action) {
    String form = contract.path("listing-edit-form", TestListings.EDITED_ID);
    String listing = contract.path("listing", TestListings.EDITED_ID);
    String authCookie = camille();
    TestUsers.OpenForm open = TestUsers.openForm(http, form, HttpHeaders.COOKIE, authCookie);

    Http.Response refused =
        post(
            form,
            authCookie + "; " + open.cookie(),
            "_csrf",
            open.token(),
            "version",
            version(open.page()),
            "action",
            action,
            "title",
            "Chaise sans action connue",
            "description",
            "Une chaise pliante en bois.",
            "condition",
            "good",
            "zone",
            "63",
            "delivery",
            "hand",
            "keywords",
            "chaise",
            "_given",
            "on");

    assertThat(refused.code()).isEqualTo(400);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(refused.body())
        .contains("<h1>Requête incorrecte</h1>")
        .doesNotContain("Exception", "<form");
    Http.Response page = http.get(listing, HttpHeaders.ACCEPT, BROWSER_ACCEPT);
    assertThat(page.code()).isEqualTo(200);
    assertThat(page.body()).doesNotContain("Chaise sans action connue");
  }

  @ParameterizedTest
  @CsvSource({"cookie, GET", "cookie, POST", "basic, GET", "basic, POST"})
  @Req({"S-05", "H-13"})
  void returns403WhenTheUserIsNotTheDonor(String credentials, String method) {
    String form = contract.path("listing-edit-form", TestListings.GUARDED_ID);
    String listing = contract.path("listing", TestListings.GUARDED_ID);
    TestUsers.OpenForm open = TestUsers.openLoginForm(http, contract);
    List<String> headers = new ArrayList<>();
    if (credentials.equals("cookie")) {
      headers.addAll(List.of(HttpHeaders.COOKIE, dominique() + "; " + open.cookie()));
    } else {
      headers.addAll(
          List.of(
              HttpHeaders.AUTHORIZATION,
              TestUsers.DOMINIQUE.basic(),
              HttpHeaders.COOKIE,
              open.cookie()));
    }
    String body = null;
    if (method.equals("POST")) {
      headers.addAll(
          List.of(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_FORM_URLENCODED_VALUE));
      body =
          TestUsers.fields(
              "_csrf",
              open.token(),
              "version",
              "0",
              "title",
              "Chaise prise par dominique",
              "description",
              "Une chaise pliante en bois.",
              "condition",
              "good",
              "zone",
              "63",
              "delivery",
              "hand",
              "keywords",
              "chaise",
              "_given",
              "on");
    }

    Http.Response refused =
        http.send(
            HttpMethod.valueOf(method),
            form,
            body,
            Stream.concat(headers.stream(), Stream.of(HttpHeaders.ACCEPT, BROWSER_ACCEPT))
                .toArray(String[]::new));
    Http.Response refusedForJson =
        http.send(
            HttpMethod.valueOf(method),
            form,
            body,
            Stream.concat(
                    headers.stream(),
                    Stream.of(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE))
                .toArray(String[]::new));

    assertThat(refused.code()).isEqualTo(403);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(refused.body())
        .contains("<h1>Interdit</h1>")
        .doesNotContain("Exception", "<form", "Une chaise pliante");
    assertThat(refusedForJson.code()).isEqualTo(406);
    assertThat(
            refusedForJson.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    Http.Response page = http.get(listing, HttpHeaders.ACCEPT, BROWSER_ACCEPT);
    assertThat(page.code()).isEqualTo(200);
    assertThat(page.body()).doesNotContain("Chaise prise par dominique");
  }

  @ParameterizedTest
  @ValueSource(strings = {"GET", "HEAD"})
  @Req("H-12")
  void returns303ToTheLoginPageForAnAnonymousBrowser(String method) {
    String form = contract.path("listing-edit-form", TestListings.BICYCLE_ID);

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
    String form = contract.path("listing-edit-form", TestListings.BICYCLE_ID);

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
    assertThat(answer.body()).doesNotContain("Vélo de ville");
  }

  @Test
  @Req("H-12")
  void returns303ToTheLoginPageWhenAnAnonymousBrowserPostsTheForm() {
    String form = contract.path("listing-edit-form", TestListings.GUARDED_ID);
    String listing = contract.path("listing", TestListings.GUARDED_ID);
    TestUsers.OpenForm open = TestUsers.openLoginForm(http, contract);

    Http.Response answer =
        post(
            form,
            open.cookie(),
            "_csrf",
            open.token(),
            "version",
            "0",
            "title",
            "Chaise postée sans compte",
            "description",
            "Une chaise pliante en bois.",
            "condition",
            "good",
            "zone",
            "63",
            "delivery",
            "hand",
            "keywords",
            "chaise",
            "_given",
            "on");

    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.header(HttpHeaders.LOCATION)).isEqualTo(loginWithRef(form));
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.headerValues(HttpHeaders.WWW_AUTHENTICATE)).isEmpty();
    assertThat(answer.headerValues(HttpHeaders.SET_COOKIE)).isEmpty();
    assertThat(answer.body()).isEmpty();
    Http.Response page = http.get(listing, HttpHeaders.ACCEPT, BROWSER_ACCEPT);
    assertThat(page.code()).isEqualTo(200);
    assertThat(page.body()).doesNotContain("Chaise postée sans compte");
  }

  @Test
  @Req({"S-02", "H-13"})
  void returns403WhenTheFormCarriesNoToken() {
    String form = contract.path("listing-edit-form", TestListings.GUARDED_ID);
    String listing = contract.path("listing", TestListings.GUARDED_ID);
    String body =
        TestUsers.fields(
            "version",
            "0",
            "title",
            "Chaise postée sans jeton",
            "description",
            "Une chaise pliante en bois.",
            "condition",
            "good",
            "zone",
            "63",
            "delivery",
            "hand",
            "keywords",
            "chaise",
            "_given",
            "on");
    String cookie = camille();

    Http.Response refused =
        http.send(
            HttpMethod.POST,
            form,
            body,
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.COOKIE,
            cookie);
    Http.Response refusedForJson =
        http.send(
            HttpMethod.POST,
            form,
            body,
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
    Http.Response page = http.get(listing, HttpHeaders.ACCEPT, BROWSER_ACCEPT);
    assertThat(page.code()).isEqualTo(200);
    assertThat(page.body()).doesNotContain("Chaise postée sans jeton");
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"H-06", "H-13"})
  void returns415AndChangesNothingWhenThePostBodyIsJson(String accept) {
    String form = contract.path("listing-edit-form", TestListings.GUARDED_ID);
    String listing = contract.path("listing", TestListings.GUARDED_ID);

    Http.Response refused =
        http.send(
            HttpMethod.POST,
            form,
            """
            {"version": 0, "title": "Chaise envoyée en JSON",
             "description": "Une chaise pliante en bois.", "condition": "good", "zone": "63",
             "delivery": "hand", "keywords": "chaise"}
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
          .doesNotContain("Exception", "<form", "Chaise envoyée en JSON");
    } else {
      assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
          .isTrue();
      assertThat(JsonPath.<Integer>read(refused.body(), "$.status")).isEqualTo(415);
      assertThat(refused.body()).doesNotContain("Chaise envoyée en JSON");
    }
    Http.Response page = http.get(listing, HttpHeaders.ACCEPT, BROWSER_ACCEPT);
    assertThat(page.code()).isEqualTo(200);
    assertThat(page.body()).doesNotContain("Chaise envoyée en JSON");
  }

  @Test
  @Req("H-05")
  void returns406AndChangesNothingWhenAcceptIsJson() {
    String form = contract.path("listing-edit-form", TestListings.GUARDED_ID);
    String listing = contract.path("listing", TestListings.GUARDED_ID);
    TestUsers.OpenForm open = TestUsers.openLoginForm(http, contract);

    Http.Response refused =
        http.send(
            HttpMethod.POST,
            form,
            TestUsers.fields(
                "_csrf",
                open.token(),
                "version",
                "0",
                "title",
                "Bureau demandé en JSON",
                "description",
                "Un bureau en chêne à trois tiroirs.",
                "condition",
                "good",
                "zone",
                "15",
                "delivery",
                "shipping",
                "keywords",
                "bureau",
                "_given",
                "on"),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.COOKIE,
            camille() + "; " + open.cookie());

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
    assertThat(refused.body()).doesNotContain("Bureau demandé en JSON");
    Http.Response page = http.get(listing, HttpHeaders.ACCEPT, BROWSER_ACCEPT);
    assertThat(page.code()).isEqualTo(200);
    assertThat(page.body())
        .contains("<h1>Bureau en chêne</h1>")
        .doesNotContain("Bureau demandé en JSON");
  }

  @Test
  @Req({"H-11", "H-13"})
  void returns404ForABrowserWhenNoListingHasTheId() {
    String form = contract.path("listing-edit-form", TestListings.NO_SUCH_ID);
    String cookie = camille();

    Http.Response missing =
        http.get(form, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, cookie);
    Http.Response missingForJson =
        http.get(
            form, HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE, HttpHeaders.COOKIE, cookie);

    assertThat(missing.code()).isEqualTo(404);
    assertThat(missing.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(missing.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(missing.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(missing.body()).contains("<h1>Non trouvé</h1>").doesNotContain("Exception", "<form");
    assertThat(missingForJson.code()).isEqualTo(406);
    assertThat(
            missingForJson.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
  }

  @Test
  @Req({"H-11", "H-13"})
  void returns410ForABrowserWhenTheListingIsDeleted() {
    String form = contract.path("listing-edit-form", TestListings.DELETED_ID);
    String cookie = camille();

    Http.Response gone =
        http.get(form, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, cookie);
    Http.Response goneForJson =
        http.get(
            form, HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE, HttpHeaders.COOKIE, cookie);

    assertThat(gone.code()).isEqualTo(410);
    assertThat(gone.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(gone.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(gone.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(gone.body())
        .contains("<h1>Ressource supprimée</h1>")
        .doesNotContain("Exception", "<form", "Étagère en pin");
    assertThat(goneForJson.code()).isEqualTo(406);
    assertThat(goneForJson.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
  }

  @Test
  @Req("S-03")
  void escapesTheTitleInTheForm() {
    Http.Response response =
        http.get(
            contract.path("listing-edit-form", TestListings.MARKUP_ID),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.COOKIE,
            dominique());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.body())
        .contains(
            "<input id=\"title\" name=\"title\""
                + " value=\"Table &lt;script&gt;alert(1)&lt;/script&gt; &amp; chaises\"")
        .contains("required>Une table et &lt;b&gt;quatre&lt;/b&gt; chaises.</textarea>")
        .doesNotContain("<script", "<b>");
  }

  /** A form with a title that is too long and a keyword that is not a slug. */
  private static String[] invalidFields(String token, String version) {
    return new String[] {
      "_csrf",
      token,
      "version",
      version,
      "title",
      TOO_LONG_TITLE,
      "description",
      "Une chaise pliante, à revoir.",
      "condition",
      "fair",
      "zone",
      "15",
      "delivery",
      "shipping",
      "keywords",
      "Chaise!",
      "given",
      "true",
      "_given",
      "on"
    };
  }

  private String camille() {
    return TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE));
  }

  private String dominique() {
    return TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.DOMINIQUE));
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

  private static String version(String page) {
    Matcher field = VERSION_FIELD.matcher(page);
    assertThat(field.find()).as("the hidden version field").isTrue();
    return field.group(1);
  }
}
