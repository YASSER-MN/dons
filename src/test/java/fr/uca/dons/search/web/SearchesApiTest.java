package fr.uca.dons.search.web;

import static fr.uca.dons.support.InlineOptions.inlineOptions;
import static fr.uca.dons.support.InlineOptions.option;
import static fr.uca.dons.support.Refusals.assertRefused;
import static fr.uca.dons.support.Refusals.loginWithRef;
import static fr.uca.dons.support.TestSearches.CAMILLE_SEARCH_ID;
import static fr.uca.dons.support.TestSearches.DOMINIQUE_SEARCH_ID;
import static fr.uca.dons.support.TestSearches.TIE_HIGHER_ID;
import static fr.uca.dons.support.TestSearches.TIE_LOWER_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.EntityTags;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.SavedSearches;
import fr.uca.dons.support.TestSearches;
import fr.uca.dons.support.TestUsers;
import java.util.List;
import java.util.Map;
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

class SearchesApiTest extends FunctionalTest {

  private static final Pattern SEARCH_URL = Pattern.compile(".*/([0-9a-f-]{36})$");

  private final SavedSearches saved = new SavedSearches();

  @AfterEach
  void deleteSavedSearches() {
    saved.deleteAll(http);
  }

  /** The search goes to a user registered for this test, so no other test reads it. */
  @Test
  @Req({"F-06", "H-02"})
  void returns201WithLocationWhenSearchIsSaved() {
    TestUsers.Registered owner = TestUsers.register(http, contract, "saver");

    Http.Response created =
        save(TestSearches.lampSearch(true), MediaTypes.HAL_JSON_VALUE, owner.account(), owner.id());

    assertThat(created.code()).isEqualTo(201);
    String location = created.header(HttpHeaders.LOCATION);
    saved.add(location, owner.account());
    assertThat(location).matches(SEARCH_URL);
    String searchId = SEARCH_URL.matcher(location).replaceAll("$1");
    assertThat(location).isEqualTo(http.url(contract.path("search", owner.id(), searchId)));
    assertThat(created.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(created.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(created.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(created.header(HttpHeaders.ETAG)).matches(EntityTags.STRONG);
    assertThat(JsonPath.<String>read(created.body(), "$._links.self.href")).isEqualTo(location);
    assertThat(JsonPath.<String>read(created.body(), "$.text")).isEqualTo("Lampe");
    assertThat(JsonPath.<String>read(created.body(), "$.zone")).isEqualTo("63");
    assertThat(JsonPath.<String>read(created.body(), "$.condition")).isNull();
    assertThat(JsonPath.<String>read(created.body(), "$.delivery")).isNull();
    assertThat(JsonPath.<List<String>>read(created.body(), "$.keywords"))
        .containsExactly("lampe", "bureau");
    assertThat(JsonPath.<Boolean>read(created.body(), "$.notify")).isTrue();
  }

  @Test
  @Req({"H-02", "T-09"})
  void returns201InHalFormsWhenClientAcceptsOnlyHalForms() {
    TestUsers.Registered owner = TestUsers.register(http, contract, "formsaver");

    Http.Response created =
        save(
            TestSearches.lampSearch(true),
            MediaTypes.HAL_FORMS_JSON_VALUE,
            owner.account(),
            owner.id());

    assertThat(created.code()).isEqualTo(201);
    String location = created.header(HttpHeaders.LOCATION);
    saved.add(location, owner.account());
    assertThat(created.contentType().equalsTypeAndSubtype(MediaTypes.HAL_FORMS_JSON)).isTrue();
    assertThat(created.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(JsonPath.<String>read(created.body(), "$._links.self.href")).isEqualTo(location);
    assertThat(JsonPath.<Map<String, Object>>read(created.body(), "$._templates"))
        .containsOnlyKeys("default", "delete");
    assertThat(JsonPath.<String>read(created.body(), "$._templates.default.method"))
        .isEqualTo("PATCH");
    assertThat(JsonPath.<String>read(created.body(), "$._templates.delete.method"))
        .isEqualTo("DELETE");
  }

  /** A JSON body is no form POST, so a browser gets the 401 page, not the login form. */
  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"H-12", "H-13"})
  void returns401WhenCredentialsAreMissing(String accept) {
    Http.Response refused =
        http.send(
            HttpMethod.POST,
            contract.path("searches", TestUsers.CAMILLE_ID),
            TestSearches.lampSearch(true),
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
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"H-11", "H-12", "H-13"})
  void returns404WhenUserIsAnother(String accept) {
    Http.Response refused = save(TestSearches.lampSearch(true), accept, TestUsers.DOMINIQUE);

    assertRefused(refused, accept, 404, "Non trouvé");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"H-11", "H-12", "H-13"})
  void returns404WhenReaderIsAnother(String accept) {
    Http.Response refused =
        http.get(
            contract.path("searches", TestUsers.CAMILLE_ID),
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.AUTHORIZATION,
            TestUsers.DOMINIQUE.basic());

    assertRefused(refused, accept, 404, "Non trouvé");
    assertThat(refused.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(refused.body()).doesNotContain("vélo");
  }

  @Test
  @Req({"H-12", "H-13"})
  void returns401WhenReaderHasNoCredentials() {
    Http.Response refused =
        http.get(
            contract.path("searches", TestUsers.CAMILLE_ID),
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE);

    assertThat(refused.code()).isEqualTo(401);
    assertThat(refused.header(HttpHeaders.WWW_AUTHENTICATE))
        .isEqualTo("Basic realm=\"dons\", charset=\"UTF-8\"");
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(JsonPath.<Integer>read(refused.body(), "$.status")).isEqualTo(401);
  }

  @Test
  @Req("H-12")
  void returns303ToLoginWhenReaderIsAnonymousBrowser() {
    String path = contract.path("searches", TestUsers.CAMILLE_ID);

    Http.Response answer = http.get(path, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.header(HttpHeaders.LOCATION))
        .isEqualTo(loginWithRef(http.url(contract.path("login")), path));
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.headerValues(HttpHeaders.WWW_AUTHENTICATE)).isEmpty();
    assertThat(answer.body()).isEmpty();
  }

  static Stream<Arguments> brokenRules() {
    return Stream.of(
        arguments(
            "unknown zone",
            """
            {"zone": "99", "keywords": [], "notify": true}
            """,
            "#/zone",
            "La zone est l'un des codes 03, 15, 43 et 63."),
        arguments(
            "text of 101 characters",
            "{\"text\": \"" + "a".repeat(101) + "\", \"keywords\": [], \"notify\": true}",
            "#/text",
            "Le texte cherché compte au plus 100 caractères."),
        arguments(
            "control character in the text",
            """
            {"text": "Lampe\\u0007", "keywords": [], "notify": true}
            """,
            "#/text",
            "Le texte cherché tient sur une ligne, sans caractère de contrôle ni caractère"
                + " invalide."),
        arguments(
            "11 keywords",
            """
            {"keywords": ["a", "b", "c", "d", "e", "f", "g", "h", "i", "j", "k"], "notify": true}
            """,
            "#/keywords",
            "La liste compte au plus 10 mots-clés distincts, chacun de 1 à 30 caractères parmi les"
                + " minuscules de a à z, les chiffres et le tiret."),
        arguments(
            "no notify member",
            """
            {"keywords": []}
            """,
            "#/notify",
            "Il faut indiquer si la recherche envoie des notifications."));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("brokenRules")
  @Req({"F-06", "H-13"})
  void returns422WhenBodyIsInvalid(String name, String body, String pointer, String detail) {
    Http.Response refused = save(body, MediaType.APPLICATION_JSON_VALUE, TestUsers.CAMILLE);

    assertThat(refused.code()).isEqualTo(422);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(refused.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(refused.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(JsonPath.<Integer>read(refused.body(), "$.status")).isEqualTo(422);
    assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].pointer"))
        .containsExactly(pointer);
    assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].detail"))
        .containsExactly(detail);
  }

  @Test
  @Req("H-13")
  void returns422PageWhenBrowserSendsInvalidBody() {
    Http.Response refused =
        save(
            "{\"zone\": \"999\", \"keywords\": [], \"notify\": true}",
            BROWSER_ACCEPT,
            TestUsers.CAMILLE);

    assertThat(refused.code()).isEqualTo(422);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(refused.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(refused.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(refused.body()).contains("<h1>Contenu non traitable</h1>");
  }

  /** The second body parses as JSON, but its notify member is a string, not a boolean. */
  static Stream<Arguments> malformedBodies() {
    return Stream.of(
            "{\"keywords\": [], \"notify\": tru", "{\"keywords\": [], \"notify\": \"yes\"}")
        .flatMap(body ->
            Stream.of(
                arguments(body, MediaType.APPLICATION_JSON_VALUE),
                arguments(body, BROWSER_ACCEPT)));
  }

  @ParameterizedTest
  @MethodSource("malformedBodies")
  @Req("H-13")
  void returns400WhenBodyIsMalformed(String body, String accept) {
    Http.Response refused = save(body, accept, TestUsers.CAMILLE);

    assertRefused(refused, accept, 400, "Requête incorrecte");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
  }

  @Test
  @Req({"F-06", "H-07", "H-10"})
  void listsSearchesOfOwner() {
    String searches = contract.path("searches", TestUsers.CAMILLE_ID);

    Http.Response page =
        http.get(
            searches,
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_FORMS_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaTypes.HAL_FORMS_JSON)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(page.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(page.header(HttpHeaders.ETAG)).matches(EntityTags.STRONG);
    assertThat(JsonPath.<String>read(page.body(), "$._links.self.href"))
        .isEqualTo(http.url(searches));
    List<String> selves = JsonPath.read(page.body(), "$._embedded.item[*]._links.self.href");
    String camille = http.url(contract.path("search", TestUsers.CAMILLE_ID, CAMILLE_SEARCH_ID));
    assertThat(selves)
        .containsSubsequence(
            camille,
            http.url(contract.path("search", TestUsers.CAMILLE_ID, TIE_HIGHER_ID)),
            http.url(contract.path("search", TestUsers.CAMILLE_ID, TIE_LOWER_ID)))
        .doesNotContain(
            http.url(contract.path("search", TestUsers.DOMINIQUE_ID, DOMINIQUE_SEARCH_ID)));
    String item = "$._embedded.item[?(@._links.self.href == '" + camille + "')]";
    assertThat(JsonPath.<List<String>>read(page.body(), item + ".text")).containsExactly("vélo");
    assertThat(JsonPath.<List<String>>read(page.body(), item + ".zone")).containsExactly("63");
    assertThat(JsonPath.<List<List<String>>>read(page.body(), item + ".keywords"))
        .containsExactly(List.of("velo", "enfant"));
    assertThat(JsonPath.<List<Boolean>>read(page.body(), item + ".notify")).containsExactly(true);
    assertThat(JsonPath.<String>read(page.body(), "$._templates.default.method")).isEqualTo("POST");
    assertThat(JsonPath.<String>read(page.body(), "$._templates.default.contentType"))
        .isEqualTo(MediaType.APPLICATION_JSON_VALUE);
    assertThat(JsonPath.<List<String>>read(page.body(), "$._templates.default.properties[*].name"))
        .containsExactlyInAnyOrder("text", "zone", "condition", "delivery", "keywords", "notify");
  }

  static Stream<Arguments> codesByLanguage() {
    return Stream.of(
        arguments(
            "fr",
            List.of(
                option("new", "Neuf"),
                option("very-good", "Très bon état"),
                option("good", "Bon état"),
                option("fair", "État correct"),
                option("for-parts", "Pour pièces")),
            List.of(
                option("hand", "Remise en main propre uniquement"),
                option("shipping", "Envoi possible"))),
        arguments(
            "en",
            List.of(
                option("new", "New"),
                option("very-good", "Very good"),
                option("good", "Good"),
                option("fair", "Fair"),
                option("for-parts", "For parts")),
            List.of(
                option("hand", "Hand delivery only"), option("shipping", "Shipping possible"))));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("codesByLanguage")
  @Req({"F-06", "T-09", "T-10"})
  void listsTheCodesOfEachFilterInTheCreateTemplate(
      String language, List<Object> conditions, List<Object> deliveries) {
    Http.Response page =
        http.get(
            contract.path("searches", TestUsers.CAMILLE_ID),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_FORMS_JSON_VALUE,
            HttpHeaders.ACCEPT_LANGUAGE,
            language,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaTypes.HAL_FORMS_JSON)).isTrue();
    assertThat(page.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo(language);
    assertThat(inlineOptions(page, "condition")).containsExactly(conditions);
    assertThat(inlineOptions(page, "zone"))
        .containsExactly(
            List.of(
                option("03", "Allier (03)"),
                option("15", "Cantal (15)"),
                option("43", "Haute-Loire (43)"),
                option("63", "Puy-de-Dôme (63)")));
    assertThat(inlineOptions(page, "delivery")).containsExactly(deliveries);
    assertThat(
            JsonPath.<List<String>>read(
                page.body(), "$._templates.default.properties[?(@.required == true)].name"))
        .containsExactly("notify");
  }

  /** XML is no form type, so the request passes the CSRF filter and reaches the mapping. */
  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("H-06")
  void returns415AndSavesNothingWhenMediaTypeIsWrong(String accept) {
    Http.Response refused =
        http.send(
            HttpMethod.POST,
            contract.path("searches", TestUsers.CAMILLE_ID),
            "<search><text>Horloge</text><notify>true</notify></search>",
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_XML_VALUE,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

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
    assertThat(textsOfCamille()).doesNotContain("Horloge");
  }

  @Test
  @Req("H-05")
  void returns406AndSavesNothingWhenAcceptIsRefused() {
    Http.Response refused =
        save(
            "{\"text\":\"Horloge\",\"keywords\":[],\"notify\":true}",
            MediaType.TEXT_HTML_VALUE,
            TestUsers.CAMILLE);

    assertThat(refused.code()).isEqualTo(406);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(refused.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(refused.body()).contains("<h1>Non acceptable</h1>");
    List<String> links = refused.headerValues(HttpHeaders.LINK);
    assertThat(links).hasSize(3);
    for (String type :
        List.of(
            MediaTypes.HAL_FORMS_JSON_VALUE,
            MediaTypes.HAL_JSON_VALUE,
            MediaType.APPLICATION_JSON_VALUE)) {
      assertThat(links)
          .anySatisfy(link ->
              assertThat(link)
                  .contains(
                      "<" + http.url(contract.path("searches", TestUsers.CAMILLE_ID)) + ">",
                      "rel=\"alternate\"",
                      "type=\"" + type + "\""));
    }
    assertThat(textsOfCamille()).doesNotContain("Horloge");
  }

  /** The texts of the first page of the searches of Camille, read through the API. */
  private List<String> textsOfCamille() {
    Http.Response page =
        http.get(
            contract.path("searches", TestUsers.CAMILLE_ID),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());
    assertThat(page.code()).isEqualTo(200);
    return JsonPath.read(page.body(), "$._embedded.item[*].text");
  }

  /** Saves the body to the searches of Camille as a JSON client of this account. */
  private Http.Response save(String body, String accept, TestUsers.Account account) {
    return save(body, accept, account, TestUsers.CAMILLE_ID);
  }

  /** Saves the body to the searches of the owner as a JSON client of this account. */
  private Http.Response save(
      String body, String accept, TestUsers.Account account, String ownerId) {
    return http.send(
        HttpMethod.POST,
        contract.path("searches", ownerId),
        body,
        HttpHeaders.CONTENT_TYPE,
        MediaType.APPLICATION_JSON_VALUE,
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.AUTHORIZATION,
        account.basic());
  }
}
