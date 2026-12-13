package fr.uca.dons.identity.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FixedClock;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestUsers;
import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.context.annotation.Import;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponentsBuilder;

@Import(FixedClock.class)
class RegistrationApiTest extends FunctionalTest {

  @Test
  @Req({"F-14", "H-02"})
  void returns201WithLocationAndTheUserWhenTheBodyIsValid() {
    Http.Response created =
        http.send(
            HttpMethod.POST,
            contract.path("users"),
            """
            {"username": "emile", "displayName": "Émile Zola", "password": "germinal-1885"}
            """,
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE);

    assertThat(created.code()).isEqualTo(201);
    assertThat(created.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(created.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(created.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    String location = created.header(HttpHeaders.LOCATION);
    String profile = URI.create(location).getPath();
    assertThat(location).isEqualTo(http.url(profile));
    Map<String, String> variables = contract.variables("user", profile);
    assertThat(variables).containsOnlyKeys("id");
    assertThat(UUID.fromString(variables.get("id")).toString()).isEqualTo(variables.get("id"));
    assertThat(JsonPath.<Map<String, Object>>read(created.body(), "$"))
        .containsOnlyKeys("displayName", "registeredAt", "_links");
    assertThat(JsonPath.<String>read(created.body(), "$._links.self.href")).isEqualTo(location);
    assertThat(JsonPath.<String>read(created.body(), "$.displayName")).isEqualTo("Émile Zola");
    assertThat(JsonPath.<String>read(created.body(), "$.registeredAt"))
        .isEqualTo("2026-06-15T08:30:00Z");
    assertThat(created.body()).doesNotContain("emile", "germinal-1885");

    Http.Response stored = http.get(profile);

    assertThat(stored.code()).isEqualTo(200);
    assertThat(JsonPath.<String>read(stored.body(), "$._links.self.href")).isEqualTo(location);
    assertThat(JsonPath.<String>read(stored.body(), "$.displayName")).isEqualTo("Émile Zola");
    assertThat(JsonPath.<String>read(stored.body(), "$.registeredAt"))
        .isEqualTo("2026-06-15T08:30:00Z");
  }

  static Stream<Arguments> brokenRules() {
    return Stream.of(
        arguments("blank username", "", "Honoré", "goriot-1835", List.of("#/username")),
        arguments("bad character", "Honore!", "Honoré", "goriot-1835", List.of("#/username")),
        arguments("2-character username", "ho", "Honoré", "goriot-1835", List.of("#/username")),
        arguments(
            "31-character username",
            "h".repeat(31),
            "Honoré",
            "goriot-1835",
            List.of("#/username", "#/username")),
        arguments("7-character password", "honore", "Honoré", "goriot1", List.of("#/password")),
        arguments(
            "73-character password",
            "honore",
            "Honoré",
            "g".repeat(73),
            List.of("#/password", "#/password")),
        arguments(
            "37 characters in 74 bytes", "honore", "Honoré", "é".repeat(37), List.of("#/password")),
        arguments("blank display name", "honore", "  ", "goriot-1835", List.of("#/displayName")),
        arguments(
            "61-character display name",
            "honore",
            "H".repeat(61),
            "goriot-1835",
            List.of("#/displayName")));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("brokenRules")
  @Req({"F-14", "H-13"})
  void returns422WithTheFieldErrorsWhenARuleIsBroken(
      String name, String username, String displayName, String password, List<String> pointers) {
    Http.Response refused = register(username, displayName, password);

    assertThat(refused.code()).isEqualTo(422);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(JsonPath.<Map<String, Object>>read(refused.body(), "$"))
        .containsOnlyKeys("type", "title", "status", "errors");
    String type = JsonPath.read(refused.body(), "$.type");
    assertThat(type).isEqualTo(http.url(validationTypePath(refused)));
    assertThat(JsonPath.<String>read(refused.body(), "$.title")).isEqualTo("Requête invalide");
    assertThat(JsonPath.<Integer>read(refused.body(), "$.status")).isEqualTo(422);
    assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].pointer"))
        .containsExactlyElementsOf(pointers);
    assertThat(JsonPath.<List<Map<String, Object>>>read(refused.body(), "$.errors"))
        .allSatisfy(error -> assertThat(error).containsOnlyKeys("pointer", "detail"));
    assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].detail"))
        .allSatisfy(detail -> assertThat(detail).isNotBlank());
    assertThat(refused.body()).doesNotContain(password);
  }

  @ParameterizedTest(name = "{1}")
  @MethodSource("unprocessableInBothFormats")
  @Req("F-14")
  void returns422WithTheMaxMemberWhenTheUsernameIsLongerThan30Characters(
      String accept, MediaType type, String statusFragment) {
    Http.Response refused =
        register("h".repeat(31), "Honoré", "goriot-1835", HttpHeaders.ACCEPT, accept);

    assertThat(refused.code()).isEqualTo(422);
    assertThat(refused.contentType().equalsTypeAndSubtype(type)).isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(refused.body()).contains(statusFragment);
    if (type.equals(MediaType.APPLICATION_PROBLEM_JSON)) {
      assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].pointer"))
          .containsExactly("#/username", "#/username");
      assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].detail"))
          .containsExactly(
              "L'identifiant compte 3 à 30 caractères parmi les minuscules de a à z, les chiffres,"
                  + " le tiret et le tiret bas.",
              "L'identifiant compte au plus 30 caractères.");
    }
  }

  @ParameterizedTest(name = "{1}")
  @MethodSource("unprocessableInBothFormats")
  @Req("F-14")
  void returns422WithTheByteMessageWhenThePasswordIsLongerThan72Bytes(
      String accept, MediaType type, String statusFragment) {
    // 37 characters of two bytes each: within the 72 characters, over the 72 bytes.
    String password = "é".repeat(37);

    Http.Response refused = register("baudelaire", "Charles", password, HttpHeaders.ACCEPT, accept);

    assertThat(refused.code()).isEqualTo(422);
    assertThat(refused.contentType().equalsTypeAndSubtype(type)).isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(refused.body()).contains(statusFragment).doesNotContain(password);
    if (type.equals(MediaType.APPLICATION_PROBLEM_JSON)) {
      assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].pointer"))
          .containsExactly("#/password");
      assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].detail"))
          .containsExactly("Le mot de passe occupe au plus 72 octets en UTF-8.");
    }
  }

  @Test
  @Req("F-14")
  void returns422WhenDisplayNameHoldsBellCharacter() {
    // The JSON escape of U+0007: the character itself is not allowed in a JSON string.
    Http.Response refused =
        register(
            "nerval",
            "Gérard\\u0007 de Nerval",
            "aurelia-1855",
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE);

    assertThat(refused.code()).isEqualTo(422);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(refused.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].pointer"))
        .containsExactly("#/displayName");
    assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].detail"))
        .containsExactly(
            "Le nom affiché tient sur une ligne, sans caractère de contrôle ni caractère"
                + " invalide.");
  }

  @Test
  @Req("F-14")
  void returnsOneEntryForEachBrokenRuleInTheFieldOrderOfTheInput() {
    Http.Response refused =
        http.send(
            HttpMethod.POST,
            contract.path("users"),
            """
            {"password": "goriot1", "displayName": "  ", "username": "ho"}
            """,
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE);

    assertThat(refused.code()).isEqualTo(422);
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].pointer"))
        .containsExactly("#/username", "#/displayName", "#/password");
  }

  @Test
  @Req({"T-10", "H-13"})
  void returnsTheMessagesInFrenchAndInEnglish() {
    Http.Response french = register("honore", "Honoré", "goriot1");
    Http.Response english =
        register("honore", "Honoré", "goriot1", HttpHeaders.ACCEPT_LANGUAGE, "en");

    assertThat(french.code()).isEqualTo(422);
    assertThat(french.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(JsonPath.<String>read(french.body(), "$.title")).isEqualTo("Requête invalide");
    assertThat(JsonPath.<List<String>>read(french.body(), "$.errors[*].detail"))
        .containsExactly("Le mot de passe compte 8 à 72 caractères.");
    assertThat(english.code()).isEqualTo(422);
    assertThat(english.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("en");
    assertThat(JsonPath.<String>read(english.body(), "$.title")).isEqualTo("Invalid request");
    assertThat(JsonPath.<List<String>>read(english.body(), "$.errors[*].detail"))
        .containsExactly("The password has 8 to 72 characters.");
  }

  @Test
  @Req("T-05")
  void returnsTheProblemTypeWithThePublicSchemeAndHostBehindAProxy() {
    Http.Response refused =
        register(
            "honore",
            "Honoré",
            "goriot1",
            "X-Forwarded-Proto",
            "https",
            "X-Forwarded-Host",
            "dons.example");

    assertThat(refused.code()).isEqualTo(422);
    assertThat(JsonPath.<String>read(refused.body(), "$.type"))
        .isEqualTo(
            UriComponentsBuilder.newInstance()
                .scheme("https")
                .host("dons.example")
                .path(validationTypePath(refused))
                .toUriString());
  }

  @Test
  @Req("H-13")
  void followsTheProblemTypeToItsPage() {
    Http.Response refused = register("honore", "Honoré", "goriot1");

    Http.Response page = http.get(validationTypePath(refused), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.body()).contains("<h1>Requête invalide</h1>");
  }

  @Test
  @Req({"F-14", "H-13"})
  void returns400WhenTheBodyDoesNotParse() {
    Http.Response refused =
        http.send(
            HttpMethod.POST,
            contract.path("users"),
            """
            {"username": "honore", "password": "goriot-1835"
            """,
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE);

    assertStatusProblem(refused, 400, "Requête incorrecte");
    assertThat(refused.body()).doesNotContain("goriot-1835", "honore", "Exception");
  }

  static Stream<Arguments> unprocessableInBothFormats() {
    return Stream.of(
        arguments(
            MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_PROBLEM_JSON, "\"status\":422"),
        arguments(BROWSER_ACCEPT, MediaType.TEXT_HTML, "<h1>Contenu non traitable</h1>"));
  }

  @ParameterizedTest(name = "{1}")
  @MethodSource("unprocessableInBothFormats")
  @Req({"F-14", "H-13"})
  void returns422InBothFormatsWhenThePasswordIsTooShort(
      String accept, MediaType type, String statusFragment) {
    Http.Response refused = register("honore", "Honoré", "goriot1", HttpHeaders.ACCEPT, accept);

    assertThat(refused.code()).isEqualTo(422);
    assertThat(refused.contentType().equalsTypeAndSubtype(type)).isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(refused.body()).contains(statusFragment).doesNotContain("goriot1");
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
  @Req({"F-14", "H-13"})
  void returns400InBothFormatsWhenTheBodyDoesNotParse(
      String accept, MediaType type, String titleFragment) {
    Http.Response refused =
        http.send(
            HttpMethod.POST,
            contract.path("users"),
            "{",
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            accept);

    assertThat(refused.code()).isEqualTo(400);
    assertThat(refused.contentType().equalsTypeAndSubtype(type)).isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(refused.body()).contains(titleFragment).doesNotContain("Exception");
  }

  @Test
  @Req({"F-14", "H-06", "H-13"})
  void returns415WhenTheBodyIsNotJson() {
    Http.Response refused =
        http.send(
            HttpMethod.POST,
            contract.path("users"),
            "<user><username>honore</username><password>goriot-1835</password></user>",
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_XML_VALUE);

    assertStatusProblem(refused, 415, "Type de média non pris en charge");
    assertThat(refused.body()).doesNotContain("goriot-1835", "honore");
  }

  @Test
  @Req({"F-14", "H-05"})
  void returns406AndCreatesNoUserWhenAcceptIsHtml() {
    Http.Response refused =
        register(
            "balzac", "Balzac", "comedie-humaine", HttpHeaders.ACCEPT, MediaType.TEXT_HTML_VALUE);

    assertThat(refused.code()).isEqualTo(406);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(refused.body())
        .contains("<h1>Non acceptable</h1>")
        .doesNotContain("comedie-humaine");
    List<String> links = refused.headerValues(HttpHeaders.LINK);
    assertThat(links).hasSize(2);
    for (String type : List.of("application/hal+json", "application/json")) {
      assertThat(links)
          .anySatisfy(link ->
              assertThat(link)
                  .contains(
                      "<" + http.url(contract.path("users")) + ">",
                      "rel=\"alternate\"",
                      "type=\"" + type + "\""));
    }

    Http.Response withThePasswordOfTheBody =
        http.send(
            HttpMethod.GET,
            contract.path("root"),
            null,
            HttpHeaders.AUTHORIZATION,
            new TestUsers.Account("balzac", "comedie-humaine").basic());
    assertThat(withThePasswordOfTheBody.code()).isEqualTo(401);
  }

  @Test
  @Req({"F-14", "H-05"})
  void returns406AndCreatesNoUserWhenOnlyHalFormsIsAcceptable() {
    Http.Response refused =
        register(
            "sand",
            "George Sand",
            "indiana-1832",
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_FORMS_JSON_VALUE);

    assertThat(refused.code()).isEqualTo(406);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(JsonPath.<Integer>read(refused.body(), "$.status")).isEqualTo(406);
    assertThat(refused.body()).doesNotContain("indiana-1832");
    List<String> links = refused.headerValues(HttpHeaders.LINK);
    assertThat(links).hasSize(2);
    for (String type : List.of("application/hal+json", "application/json")) {
      assertThat(links)
          .anySatisfy(link ->
              assertThat(link)
                  .contains(
                      "<" + http.url(contract.path("users")) + ">",
                      "rel=\"alternate\"",
                      "type=\"" + type + "\""));
    }

    Http.Response sameRequestAsHal =
        register(
            "sand", "George Sand", "indiana-1832", HttpHeaders.ACCEPT, MediaTypes.HAL_JSON_VALUE);

    assertThat(sameRequestAsHal.code()).isEqualTo(201);
  }

  @Test
  @Req({"F-14", "H-13"})
  void returns409WhenTheUsernameIsTaken() {
    Http.Response refused = register(TestUsers.CAMILLE.username(), "Camille", "rodin-1840-atelier");

    assertStatusProblem(refused, 409, "Conflit");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(refused.body()).doesNotContain("rodin-1840-atelier", TestUsers.CAMILLE.username());

    Http.Response withTheNewPassword =
        http.send(
            HttpMethod.GET,
            contract.path("root"),
            null,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic("rodin-1840-atelier"));
    Http.Response withTheFirstPassword =
        http.send(
            HttpMethod.GET,
            contract.path("root"),
            null,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(withTheNewPassword.code()).isEqualTo(401);
    assertThat(withTheFirstPassword.code()).isEqualTo(200);
  }

  @Test
  @Req("S-02")
  void needsNoCsrfTokenWithHttpBasic() {
    Http.Response created =
        register(
            "colette",
            "Colette",
            "claudine-1900",
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(created.code()).isEqualTo(201);
    assertThat(created.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(created.headerValues(HttpHeaders.SET_COOKIE)).isEmpty();
    assertThat(JsonPath.<String>read(created.body(), "$.displayName")).isEqualTo("Colette");
  }

  @Test
  @Req("S-02")
  void returns403WhenTheAuthCookieComesWithNoToken() {
    Http.Response refused =
        register(
            "marcel",
            "Marcel Proust",
            "swann-1913",
            HttpHeaders.COOKIE,
            Http.AUTH_COOKIE + "=not-a-valid-token");

    assertStatusProblem(refused, 403, "Interdit");
    assertThat(refused.body()).doesNotContain("swann-1913", "marcel");

    Http.Response asTheRefusedUser =
        http.get(
            contract.path("root"),
            HttpHeaders.AUTHORIZATION,
            new TestUsers.Account("marcel", "swann-1913").basic());

    assertThat(asTheRefusedUser.code()).isEqualTo(401);
  }

  // RFC 9457, section 4.2.1: with the type about:blank, the title is the status phrase.
  private static void assertStatusProblem(Http.Response response, int status, String title) {
    assertThat(response.code()).isEqualTo(status);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(JsonPath.<Integer>read(response.body(), "$.status")).isEqualTo(status);
    assertThat(JsonPath.<String>read(response.body(), "$.title")).isEqualTo(title);
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$"))
        .doesNotContainKey("errors");
  }

  private String validationTypePath(Http.Response refused) {
    String path = URI.create(JsonPath.<String>read(refused.body(), "$.type")).getPath();
    assertThat(contract.variables("problem", path)).containsExactly(entry("code", "validation"));
    return path;
  }

  private Http.Response register(
      String username, String displayName, String password, String... headers) {
    String body =
        """
        {"username": "%s", "displayName": "%s", "password": "%s"}
        """
            .formatted(username, displayName, password);
    String[] sent = Arrays.copyOf(headers, headers.length + 2);
    sent[headers.length] = HttpHeaders.CONTENT_TYPE;
    sent[headers.length + 1] = MediaType.APPLICATION_JSON_VALUE;
    return http.send(HttpMethod.POST, contract.path("users"), body, sent);
  }
}
