package fr.uca.dons.search.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestSearches;
import fr.uca.dons.support.TestUsers;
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

class SearchEditFormTest extends FunctionalTest {

  private static final Pattern FORM = Pattern.compile("<form .*?</form>", Pattern.DOTALL);

  /** A search that a test saved for its own user: its item path and the path of its edit form. */
  private record Owned(TestUsers.Registered owner, String path, String form) {}

  private final List<Owned> created = new ArrayList<>();

  /** A test that deleted its search removes it from the list, so only the others are deleted. */
  @AfterEach
  void deleteCreatedSearches() {
    created.forEach(search -> TestSearches.delete(http, search.owner().account(), search.path()));
  }

  @Test
  @Req({"F-08", "S-02"})
  void showsNotifyBoxAndDeleteButton() {
    String form = camilleForm();

    Http.Response page =
        http.get(form, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, camille());

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(page.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(page.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(page.headerValues(HttpHeaders.LINK)).isEmpty();
    assertThat(page.body())
        .contains("<html lang=\"fr\">", "<h1>Modifier la recherche</h1>")
        .containsOnlyOnce("<h1>")
        .containsSubsequence(
            "<dt>Texte</dt><dd>vélo</dd>",
            "<dt>Zone</dt><dd>Puy-de-Dôme (63)</dd>",
            "<dt>Mots-clés</dt><dd>velo</dd><dd>enfant</dd>")
        .doesNotContain("rel=\"alternate\"", "role=\"alert\"", "<input id=\"text\"");
    Matcher found = FORM.matcher(page.body());
    assertThat(found.find()).as("the edit form").isTrue();
    String edit = found.group();
    assertThat(found.find()).as("the delete form").isTrue();
    String delete = found.group();
    assertThat(found.find()).as("a third form").isFalse();
    assertThat(edit)
        .startsWith("<form method=\"post\" action=\"" + http.url(form) + "\">")
        .contains(
            "<input type=\"hidden\" name=\"version\" value=\"0\">",
            "<input type=\"checkbox\" id=\"notifies\" name=\"notifies\" value=\"true\" checked>",
            "<label for=\"notifies\">Notifications</label>",
            "<button type=\"submit\">Enregistrer</button>")
        .doesNotContain("name=\"action\"");
    assertThat(delete)
        .startsWith("<form method=\"post\" action=\"" + http.url(form) + "\">")
        .contains(
            "<input type=\"hidden\" name=\"version\" value=\"0\">",
            "<input type=\"hidden\" name=\"action\" value=\"delete\">",
            "<button type=\"submit\">Supprimer la recherche</button>")
        .doesNotContain("checkbox");
    for (String each : new String[] {edit, delete}) {
      Matcher field = TestUsers.CSRF_FIELD.matcher(each);
      assertThat(field.find()).as("the hidden CSRF field").isTrue();
      assertThat(field.group(1)).isNotBlank();
    }
  }

  @Test
  @Req("F-08")
  void showsBoxUncheckedWhenSearchDoesNotNotify() {
    String form =
        contract.path("search-edit-form", TestUsers.DOMINIQUE_ID, TestSearches.DOMINIQUE_SEARCH_ID);
    String dominique = TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.DOMINIQUE));

    Http.Response page =
        http.get(form, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.COOKIE, dominique);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(page.body())
        .contains(
            "<h1>Modifier la recherche</h1>",
            "<input type=\"checkbox\" id=\"notifies\" name=\"notifies\" value=\"true\">")
        .doesNotContain(" checked", "<dt>Texte</dt>", "<dt>Zone</dt>", "<dt>Mots-clés</dt>");
  }

  /** Each form post starts from the other state, so the 303 proves a change. */
  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  @Req({"F-08", "H-03"})
  void returns303ToSearchWhenNotifyIsChanged(boolean notifies) {
    Owned search = save("editnotify", !notifies);
    String tag = read(search).header(HttpHeaders.ETAG);

    Http.Response answer =
        notifies
            ? submit(search, "version", "0", "notifies", "true")
            : submit(search, "version", "0");

    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.header(HttpHeaders.LOCATION)).isEqualTo(http.url(search.path()));
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.body()).isEmpty();
    Http.Response after = read(search);
    assertThat(JsonPath.<Boolean>read(after.body(), "$.notify")).isEqualTo(notifies);
    assertThat(after.header(HttpHeaders.ETAG)).isNotEqualTo(tag);
  }

  /** The page shows the box as sent and the version read now, so the form can be sent again. */
  @Test
  @Req("F-08")
  void returns409WithCurrentVersionWhenVersionIsStale() {
    Owned search = save("editstale", false);
    assertThat(submit(search, "version", "0", "notifies", "true").code()).isEqualTo(303);
    String tag = read(search).header(HttpHeaders.ETAG);

    Http.Response answer = submit(search, "version", "0");

    assertThat(answer.code()).isEqualTo(409);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(answer.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(answer.body())
        .contains(
            "<h1>Modifier la recherche</h1>",
            "<ul role=\"alert\">\n"
                + "<li>Cette recherche a changé depuis l&#39;ouverture du formulaire. Vérifiez"
                + " la case, puis enregistrez de nouveau.</li>\n"
                + "</ul>",
            "<input type=\"checkbox\" id=\"notifies\" name=\"notifies\" value=\"true\">")
        .containsOnlyOnce("<h1>")
        .doesNotContain(" checked", "<input type=\"hidden\" name=\"version\" value=\"0\">");
    assertThat(answer.body())
        .containsSubsequence(
            "<input type=\"hidden\" name=\"version\" value=\"1\">",
            "<input type=\"hidden\" name=\"version\" value=\"1\">");
    Matcher field = TestUsers.CSRF_FIELD.matcher(answer.body());
    assertThat(field.find()).as("the hidden CSRF field").isTrue();
    Http.Response after = read(search);
    assertThat(JsonPath.<Boolean>read(after.body(), "$.notify")).isTrue();
    assertThat(after.header(HttpHeaders.ETAG)).isEqualTo(tag);
  }

  @Test
  @Req("H-03")
  void returns303ToSearchesWhenDeleted() {
    Owned search = save("editdelete", true);

    Http.Response answer = submit(search, "version", "0", "action", "delete");

    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.header(HttpHeaders.LOCATION))
        .isEqualTo(http.url(contract.path("searches", search.owner().id())));
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.body()).isEmpty();
    Http.Response gone =
        http.get(
            search.path(),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            search.owner().account().basic());
    assertThat(gone.code()).isEqualTo(404);
    created.remove(search);
  }

  @Test
  void returns409WhenDeleteFormHasStaleVersion() {
    Owned search = save("deletestale", false);
    assertThat(submit(search, "version", "0", "notifies", "true").code()).isEqualTo(303);
    String tag = read(search).header(HttpHeaders.ETAG);

    Http.Response answer = submit(search, "version", "0", "action", "delete");

    assertThat(answer.code()).isEqualTo(409);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(answer.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(answer.body())
        .contains(
            "<ul role=\"alert\">\n"
                + "<li>Cette recherche a changé depuis l&#39;ouverture du formulaire. Relisez-la"
                + " avant de la supprimer.</li>\n"
                + "</ul>",
            "<input type=\"checkbox\" id=\"notifies\" name=\"notifies\" value=\"true\" checked>")
        .containsSubsequence(
            "<input type=\"hidden\" name=\"version\" value=\"1\">",
            "<input type=\"hidden\" name=\"version\" value=\"1\">")
        .doesNotContain("<input type=\"hidden\" name=\"version\" value=\"0\">");
    Http.Response after = read(search);
    assertThat(after.header(HttpHeaders.ETAG)).isEqualTo(tag);
  }

  /**
   * The version names the state that the form showed: without it the request is malformed. The form
   * has no JSON representation, so a JSON reader gets 406 before any field is read.
   */
  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "     | " + BROWSER_ACCEPT + " | 400 | text/html",
        "one  | " + BROWSER_ACCEPT + " | 400 | text/html",
        "     | application/json   | 406 | application/problem+json",
        "one  | application/json   | 406 | application/problem+json"
      })
  @Req("H-13")
  void returns400WhenVersionIsMissingOrNotNumber(
      String version, String accept, int status, String mediaType) {
    Owned search = save("editversion", false);
    String tag = read(search).header(HttpHeaders.ETAG);

    Http.Response refused =
        version == null
            ? submitAccepting(search, accept, "notifies", "true")
            : submitAccepting(search, accept, "version", version, "notifies", "true");

    assertThat(refused.code()).isEqualTo(status);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.parseMediaType(mediaType)))
        .isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    if (status == 400) {
      assertThat(refused.body())
          .contains("<h1>Requête incorrecte</h1>")
          .doesNotContain("<form", "Exception");
    } else {
      assertThat(JsonPath.<Integer>read(refused.body(), "$.status")).isEqualTo(406);
    }
    Http.Response after = read(search);
    assertThat(JsonPath.<Boolean>read(after.body(), "$.notify")).isFalse();
    assertThat(after.header(HttpHeaders.ETAG)).isEqualTo(tag);
  }

  /**
   * A box value that does not convert binds null, which would read as off: the body is malformed.
   * The search notifies, so a save would show. The form has no JSON representation: 406.
   */
  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        BROWSER_ACCEPT + " | 400 | text/html",
        "application/json   | 406 | application/problem+json"
      })
  @Req("H-13")
  void returns400WhenBoxValueIsNotBoolean(String accept, int status, String mediaType) {
    Owned search = save("editbox", true);
    String tag = read(search).header(HttpHeaders.ETAG);

    Http.Response refused = submitAccepting(search, accept, "version", "0", "notifies", "maybe");

    assertThat(refused.code()).isEqualTo(status);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.parseMediaType(mediaType)))
        .isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    if (status == 400) {
      assertThat(refused.body())
          .contains("<h1>Requête incorrecte</h1>")
          .doesNotContain("<form", "Exception");
    } else {
      assertThat(JsonPath.<Integer>read(refused.body(), "$.status")).isEqualTo(406);
    }
    Http.Response after = read(search);
    assertThat(JsonPath.<Boolean>read(after.body(), "$.notify")).isTrue();
    assertThat(after.header(HttpHeaders.ETAG)).isEqualTo(tag);
  }

  /** The edit form posts no action and the delete form posts `delete`: any other is malformed. */
  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "share   | " + BROWSER_ACCEPT + " | 400 | text/html",
        "ddddddd | " + BROWSER_ACCEPT + " | 400 | text/html",
        "share   | application/json   | 406 | application/problem+json",
        "ddddddd | application/json   | 406 | application/problem+json"
      })
  @Req("H-13")
  void returns400WhenActionIsUnknown(String action, String accept, int status, String mediaType) {
    Owned search = save("editaction", false);
    String tag = read(search).header(HttpHeaders.ETAG);

    Http.Response refused =
        submitAccepting(search, accept, "version", "0", "notifies", "true", "action", action);

    assertThat(refused.code()).isEqualTo(status);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.parseMediaType(mediaType)))
        .isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    if (status == 400) {
      assertThat(refused.body())
          .contains("<h1>Requête incorrecte</h1>")
          .doesNotContain("<form", "Exception");
    } else {
      assertThat(JsonPath.<Integer>read(refused.body(), "$.status")).isEqualTo(406);
    }
    Http.Response after = read(search);
    assertThat(JsonPath.<Boolean>read(after.body(), "$.notify")).isFalse();
    assertThat(after.header(HttpHeaders.ETAG)).isEqualTo(tag);
  }

  /**
   * The POST sends no version: only the 400 of the version refuses it, so a 404 shows that the
   * owner check runs first. The form has no JSON representation, so a JSON reader gets 406.
   */
  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "another | GET  | " + BROWSER_ACCEPT + " | 404 | text/html",
        "another | POST | " + BROWSER_ACCEPT + " | 404 | text/html",
        "unknown | GET  | " + BROWSER_ACCEPT + " | 404 | text/html",
        "unknown | POST | " + BROWSER_ACCEPT + " | 404 | text/html",
        "another | GET  | application/json   | 406 | application/problem+json",
        "another | POST | application/json   | 406 | application/problem+json",
        "unknown | GET  | application/json   | 406 | application/problem+json",
        "unknown | POST | application/json   | 406 | application/problem+json"
      })
  @Req({"H-11", "H-12", "S-05", "H-13"})
  void returns404WhenSearchIsNotTheReaders(
      String target, String method, String accept, int status, String mediaType) {
    String form =
        target.equals("another")
            ? camilleForm()
            : contract.path(
                "search-edit-form", TestUsers.DOMINIQUE_ID, "00000000-0000-4000-8000-000000000000");
    String dominique = TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.DOMINIQUE));
    TestUsers.OpenForm open =
        TestUsers.openForm(
            http,
            contract.path(
                "search-edit-form", TestUsers.DOMINIQUE_ID, TestSearches.DOMINIQUE_SEARCH_ID),
            HttpHeaders.COOKIE,
            dominique);
    String cookies = dominique + "; " + open.cookie();

    Http.Response refused =
        method.equals("GET")
            ? http.get(form, HttpHeaders.ACCEPT, accept, HttpHeaders.COOKIE, cookies)
            : http.send(
                HttpMethod.POST,
                form,
                TestUsers.fields("_csrf", open.token(), "notifies", "true"),
                HttpHeaders.CONTENT_TYPE,
                MediaType.APPLICATION_FORM_URLENCODED_VALUE,
                HttpHeaders.ACCEPT,
                accept,
                HttpHeaders.COOKIE,
                cookies);

    assertThat(refused.code()).isEqualTo(status);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.parseMediaType(mediaType)))
        .isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    if (status == 404) {
      assertThat(refused.body()).contains("<h1>Non trouvé</h1>").doesNotContain("<form", "vélo");
    } else {
      assertThat(JsonPath.<Integer>read(refused.body(), "$.status")).isEqualTo(406);
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"H-06", "H-13"})
  void returns415AndChangesNothingWhenBodyIsJson(String accept) {
    Owned search = save("editjson", false);
    String tag = read(search).header(HttpHeaders.ETAG);

    Http.Response refused =
        http.send(
            HttpMethod.POST,
            search.form(),
            "{\"version\":0,\"notifies\":true}",
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.AUTHORIZATION,
            search.owner().account().basic());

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
    Http.Response after = read(search);
    assertThat(JsonPath.<Boolean>read(after.body(), "$.notify")).isFalse();
    assertThat(after.header(HttpHeaders.ETAG)).isEqualTo(tag);
  }

  /** The same fields with the browser Accept change the box: only the Accept is refused. */
  @Test
  @Req("H-05")
  void returns406AndChangesNothingWhenAcceptIsJson() {
    Owned search = save("editaccept", false);
    String tag = read(search).header(HttpHeaders.ETAG);

    Http.Response refused =
        submitAccepting(
            search, MediaType.APPLICATION_JSON_VALUE, "version", "0", "notifies", "true");

    assertThat(refused.code()).isEqualTo(406);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(refused.headerValues(HttpHeaders.LINK))
        .singleElement()
        .asString()
        .contains("<" + http.url(search.form()) + ">", "rel=\"alternate\"", "type=\"text/html\"");
    assertThat(JsonPath.<Integer>read(refused.body(), "$.status")).isEqualTo(406);
    Http.Response after = read(search);
    assertThat(JsonPath.<Boolean>read(after.body(), "$.notify")).isFalse();
    assertThat(after.header(HttpHeaders.ETAG)).isEqualTo(tag);
    assertThat(submit(search, "version", "0", "notifies", "true").code()).isEqualTo(303);
  }

  /** The auth cookie alone signs the request in: without the token a forged form must not pass. */
  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"S-02", "H-13"})
  void returns403WhenFormCarriesNoToken(String accept) {
    Owned search = save("editcsrf", false);
    String tag = read(search).header(HttpHeaders.ETAG);
    String authCookie =
        TestUsers.authCookie(TestUsers.login(http, contract, search.owner().account()));

    Http.Response refused =
        http.send(
            HttpMethod.POST,
            search.form(),
            TestUsers.fields("version", "0", "action", "delete"),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.COOKIE,
            authCookie);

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
    assertThat(read(search).header(HttpHeaders.ETAG)).isEqualTo(tag);
  }

  @ParameterizedTest
  @ValueSource(strings = {"GET", "POST"})
  @Req("H-12")
  void returns303ToLoginWhenBrowserIsAnonymous(String method) {
    String form = camilleForm();

    Http.Response answer = anonymous(HttpMethod.valueOf(method), form, BROWSER_ACCEPT);

    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.header(HttpHeaders.LOCATION)).isEqualTo(loginWithRef(form));
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.headerValues(HttpHeaders.WWW_AUTHENTICATE)).isEmpty();
    assertThat(answer.headerValues(HttpHeaders.SET_COOKIE)).isEmpty();
    assertThat(answer.body()).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {"GET", "POST"})
  @Req({"H-12", "H-13"})
  void returns401WhenApiClientIsAnonymous(String method) {
    Http.Response answer =
        anonymous(HttpMethod.valueOf(method), camilleForm(), MediaType.APPLICATION_JSON_VALUE);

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

  /** Saves a search with a text for a user registered for this test; deleted after the test. */
  private Owned save(String prefix, boolean notifies) {
    TestUsers.Registered owner = TestUsers.register(http, contract, prefix);
    String path =
        TestSearches.create(
            http, contract, owner, "{\"text\":\"Armoire\",\"notify\":%s}".formatted(notifies));
    String searchId = path.substring(path.lastIndexOf('/') + 1);
    Owned search = new Owned(owner, path, contract.path("search-edit-form", owner.id(), searchId));
    created.add(search);
    return search;
  }

  /** The search through the API, as its owner. */
  private Http.Response read(Owned search) {
    Http.Response read =
        http.get(
            search.path(),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            search.owner().account().basic());
    assertThat(read.code()).isEqualTo(200);
    return read;
  }

  /** Opens the edit form as the owner and sends these fields with its token, as a browser does. */
  private Http.Response submit(Owned search, String... fields) {
    return submitAccepting(search, BROWSER_ACCEPT, fields);
  }

  private Http.Response submitAccepting(Owned search, String accept, String... fields) {
    String authCookie =
        TestUsers.authCookie(TestUsers.login(http, contract, search.owner().account()));
    TestUsers.OpenForm open =
        TestUsers.openForm(http, search.form(), HttpHeaders.COOKIE, authCookie);
    String[] withToken = new String[fields.length + 2];
    withToken[0] = "_csrf";
    withToken[1] = open.token();
    System.arraycopy(fields, 0, withToken, 2, fields.length);
    return http.send(
        HttpMethod.POST,
        search.form(),
        TestUsers.fields(withToken),
        HttpHeaders.CONTENT_TYPE,
        MediaType.APPLICATION_FORM_URLENCODED_VALUE,
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.COOKIE,
        authCookie + "; " + open.cookie());
  }

  /** A POST carries the token of the login form, so that the CSRF filter lets it reach the rule. */
  private Http.Response anonymous(HttpMethod method, String form, String accept) {
    if (method.equals(HttpMethod.GET)) {
      return http.get(form, HttpHeaders.ACCEPT, accept);
    }
    TestUsers.OpenForm open = TestUsers.openLoginForm(http, contract);
    return http.send(
        method,
        form,
        TestUsers.fields("_csrf", open.token(), "version", "0"),
        HttpHeaders.CONTENT_TYPE,
        MediaType.APPLICATION_FORM_URLENCODED_VALUE,
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.COOKIE,
        open.cookie());
  }

  private String camille() {
    return TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE));
  }

  private String camilleForm() {
    return contract.path("search-edit-form", TestUsers.CAMILLE_ID, TestSearches.CAMILLE_SEARCH_ID);
  }

  // The server writes the slash of the target percent-encoded.
  private String loginWithRef(String target) {
    return UriComponentsBuilder.fromUriString(http.url(contract.path("login")))
        .queryParam("ref", URLEncoder.encode(target, StandardCharsets.UTF_8))
        .build(true)
        .toUriString();
  }
}
