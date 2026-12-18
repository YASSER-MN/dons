package fr.uca.dons.identity.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Pages;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestApplication;
import fr.uca.dons.support.TestUsers;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

class UserProfileTest extends FunctionalTest {

  private static final String NO_SUCH_ID = "00000000-0000-4000-8000-000000000000";

  /** A HAL-FORMS document needs at least one entry in `_templates`, and a profile has none. */
  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"*/*", "image/avif,image/webp,*/*"})
  @Req("T-08")
  void returnsHalWithTheDisplayNameAndTheRegistrationDateWhenAcceptIsMissingOrWildcard(
      String accept) {
    Http.Response response =
        accept == null ? http.get(profile()) : http.get(profile(), HttpHeaders.ACCEPT, accept);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(response.header(HttpHeaders.LINK))
        .contains("<" + http.url(profile()) + ">", "rel=\"alternate\"", "type=\"text/html\"");
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$"))
        .containsOnlyKeys("displayName", "registeredAt", "_links");
    assertThat(JsonPath.<String>read(response.body(), "$._links.self.href"))
        .isEqualTo(http.url(profile()));
    assertThat(JsonPath.<String>read(response.body(), "$.displayName")).isEqualTo("Camille Martin");
    assertThat(JsonPath.<String>read(response.body(), "$.registeredAt"))
        .isEqualTo("2026-01-15T10:00:00Z");
  }

  @ParameterizedTest
  @ValueSource(
      strings = {"application/hal+json", "application/json", "application/json, */*;q=0.5"})
  @Req("T-08")
  void returnsHalWithNoTemplatesWhenAcceptIsJsonOrHal(String accept) {
    MediaType expected =
        accept.startsWith(MediaTypes.HAL_JSON_VALUE)
            ? MediaTypes.HAL_JSON
            : MediaType.APPLICATION_JSON;

    Http.Response response = http.get(profile(), HttpHeaders.ACCEPT, accept);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(expected)).isTrue();
    assertThat(response.header(HttpHeaders.ETAG)).startsWith("\"");
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$"))
        .containsOnlyKeys("displayName", "registeredAt", "_links");
    assertThat(JsonPath.<String>read(response.body(), "$._links.self.href"))
        .isEqualTo(http.url(profile()));
  }

  @Test
  @Req({"T-08", "T-07", "F-14"})
  void returnsThePageWithTheDisplayNameAndTheRegistrationDateForABrowser() {
    Http.Response response = http.get(profile(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(response.header(HttpHeaders.ETAG)).startsWith("W/\"");
    assertThat(response.header(HttpHeaders.LINK))
        .contains(
            "<" + http.url(profile()) + ">", "rel=\"alternate\"", "type=\"application/hal+json\"");
    assertThat(response.body())
        .contains("<html lang=\"fr\">", "<h1>Camille Martin</h1>")
        .containsOnlyOnce("<h1>")
        .contains(
            "<link rel=\"alternate\" type=\"application/hal+json\" href=\""
                + http.url(profile())
                + "\">")
        .contains("Inscription le <time datetime=\"2026-01-15T10:00:00Z\">15 janvier 2026</time>")
        .doesNotContain("<script", "<form", "_csrf");
  }

  @Test
  @Req("T-10")
  void returnsThePageInEnglishWhenAcceptLanguageIsEnglish() {
    Http.Response response =
        http.get(profile(), HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.ACCEPT_LANGUAGE, "en");

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("en");
    assertThat(response.body())
        .contains("<html lang=\"en\">", "<h1>Camille Martin</h1>")
        .contains("Registered on <time datetime=\"2026-01-15T10:00:00Z\">January 15, 2026</time>");
  }

  @ParameterizedTest
  @ValueSource(strings = {BROWSER_ACCEPT, "application/hal+json", "application/json"})
  @Req("F-14")
  void returnsNoUsernameInAnyRepresentation(String accept) {
    Http.Response response = http.get(profile(), HttpHeaders.ACCEPT, accept);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.body())
        .contains("Camille Martin")
        .doesNotContain(TestUsers.CAMILLE.username(), "username");
  }

  @ParameterizedTest
  @ValueSource(strings = {BROWSER_ACCEPT, "application/hal+json", "application/json"})
  @Req("H-07")
  void returnsHeadersOfGetAndNoBodyOnHead(String accept) {
    Http.Response get = http.get(profile(), HttpHeaders.ACCEPT, accept);
    Http.Response head = http.head(profile(), HttpHeaders.ACCEPT, accept);

    assertThat(head.code()).isEqualTo(200);
    assertThat(head.body()).isEmpty();
    for (String name :
        List.of(
            HttpHeaders.CONTENT_TYPE,
            HttpHeaders.ETAG,
            HttpHeaders.CACHE_CONTROL,
            HttpHeaders.CONTENT_LANGUAGE,
            HttpHeaders.LINK,
            HttpHeaders.VARY)) {
      assertThat(head.header(name)).as(name).isEqualTo(get.header(name));
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {BROWSER_ACCEPT, "application/hal+json", "application/json"})
  @Req({"H-07", "H-08"})
  void returns304WithEtagCacheControlAndVaryWhenTagIsCurrent(String accept) {
    Http.Response first = http.get(profile(), HttpHeaders.ACCEPT, accept);
    String tag = first.header(HttpHeaders.ETAG);

    Http.Response second =
        http.get(profile(), HttpHeaders.ACCEPT, accept, HttpHeaders.IF_NONE_MATCH, tag);

    assertThat(first.code()).isEqualTo(200);
    assertThat(tag.startsWith("W/")).isEqualTo(accept.equals(BROWSER_ACCEPT));
    assertThat(second.code()).isEqualTo(304);
    assertThat(second.body()).isEmpty();
    assertThat(second.header(HttpHeaders.ETAG)).isEqualTo(tag);
    assertThat(second.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("public, max-age=300");
    assertThat(second.header(HttpHeaders.VARY)).isEqualTo(Http.VARY);
  }

  @ParameterizedTest
  @ValueSource(strings = {BROWSER_ACCEPT, "application/hal+json"})
  @Req("H-07")
  void returnsAnotherTagWhenTheLanguageChanges(String accept) {
    String french = http.get(profile(), HttpHeaders.ACCEPT, accept).header(HttpHeaders.ETAG);
    String english =
        http.get(profile(), HttpHeaders.ACCEPT, accept, HttpHeaders.ACCEPT_LANGUAGE, "en")
            .header(HttpHeaders.ETAG);

    assertThat(french).isNotBlank();
    assertThat(english).isNotBlank().isNotEqualTo(french);
  }

  @Test
  @Req("H-07")
  void returnsAnotherTagWhenTheMediaTypeChanges() {
    String hal =
        http.get(profile(), HttpHeaders.ACCEPT, MediaTypes.HAL_JSON_VALUE).header(HttpHeaders.ETAG);
    String json =
        http.get(profile(), HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
            .header(HttpHeaders.ETAG);

    assertThat(hal).isNotBlank();
    assertThat(json).isNotBlank().isNotEqualTo(hal);
  }

  /**
   * Each start listens on another port, and the links hold the port. The forwarded headers give
   * both starts the same public URL, as a reverse proxy does for two instances.
   */
  @Test
  @Req("H-08")
  void returnsTheSameTagAfterAContextRestart() {
    List<String> firstStart = tagsOfANewStart();
    List<String> secondStart = tagsOfANewStart();

    assertThat(firstStart).hasSize(2).doesNotHaveDuplicates().doesNotContainNull();
    assertThat(secondStart).isEqualTo(firstStart);
  }

  @ParameterizedTest
  // The upper-case id is the id of camille: each user has one URL, in lower case.
  @ValueSource(strings = {NO_SUCH_ID, "not-a-uuid", "3F6C1C52-9A47-4C0E-8A0B-2D1E5F7A9B01"})
  @Req({"H-11", "H-13"})
  void returns404AsProblemJsonAndAsHtmlWhenNoUserHasTheId(String id) {
    String path = contract.path("user", id);

    Http.Response api = http.get(path);
    Http.Response browser = http.get(path, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(api.code()).isEqualTo(404);
    assertThat(api.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON)).isTrue();
    assertThat(api.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(api.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(JsonPath.<Integer>read(api.body(), "$.status")).isEqualTo(404);
    assertThat(JsonPath.<String>read(api.body(), "$.title")).isEqualTo("Non trouvé");
    assertThat(api.body()).doesNotContain(id);

    assertThat(browser.code()).isEqualTo(404);
    assertThat(browser.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(browser.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(browser.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(browser.body()).contains("<h1>Non trouvé</h1>");
  }

  @Test
  @Req("H-05")
  void returns406WithOneLinkAlternateForEachRepresentationWhenAcceptIsXml() {
    Http.Response response =
        http.get(profile(), HttpHeaders.ACCEPT, MediaType.APPLICATION_XML_VALUE);

    assertThat(response.code()).isEqualTo(406);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertTheAlternatesOfThePageHalAndJson(response.headerValues(HttpHeaders.LINK));
  }

  @Test
  @Req({"H-05", "T-08"})
  void returns406WithTheAlternatesOfThePageHalAndJsonWhenOnlyHalFormsIsAcceptable() {
    Http.Response response =
        http.get(profile(), HttpHeaders.ACCEPT, MediaTypes.HAL_FORMS_JSON_VALUE);

    assertThat(response.code()).isEqualTo(406);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(JsonPath.<Integer>read(response.body(), "$.status")).isEqualTo(406);
    assertTheAlternatesOfThePageHalAndJson(response.headerValues(HttpHeaders.LINK));
  }

  @ParameterizedTest
  @ValueSource(strings = {BROWSER_ACCEPT, "application/hal+json"})
  @Req({"H-07", "H-10"})
  void returnsThePublicPolicyWithNoCredentialsAndThePrivateOneWithCredentials(String accept) {
    Http.Response anonymous = http.get(profile(), HttpHeaders.ACCEPT, accept);
    Http.Response authenticated =
        http.get(
            profile(),
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.AUTHORIZATION,
            TestUsers.DOMINIQUE.basic());

    assertThat(anonymous.code()).isEqualTo(200);
    assertThat(anonymous.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("public, max-age=300");
    assertThat(authenticated.code()).isEqualTo(200);
    assertThat(authenticated.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("private, no-cache");
  }

  @Test
  @Req("F-10")
  void linksTheFavoritesForTheOwner() {
    Http.Response response =
        http.get(
            profile(),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(response.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("private, no-cache");
    assertThat(JsonPath.<String>read(response.body(), "$._links['dons:favorites'].href"))
        .isEqualTo(http.url(contract.path("favorites", TestUsers.CAMILLE_ID)));
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$"))
        .containsOnlyKeys("displayName", "registeredAt", "_links");
  }

  @Test
  @Req("F-06")
  void linksSearchesForSelf() {
    Http.Response response =
        http.get(
            profile(),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(response.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("private, no-cache");
    assertThat(JsonPath.<String>read(response.body(), "$._links['dons:searches'].href"))
        .isEqualTo(http.url(contract.path("searches", TestUsers.CAMILLE_ID)));
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$"))
        .containsOnlyKeys("displayName", "registeredAt", "_links");
  }

  @Test
  @Req("F-07")
  void linksNotificationsForSelf() {
    Http.Response response =
        http.get(
            profile(),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(response.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("private, no-cache");
    assertThat(JsonPath.<String>read(response.body(), "$._links['dons:notifications'].href"))
        .isEqualTo(http.url(contract.path("notifications", TestUsers.CAMILLE_ID)));
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$"))
        .containsOnlyKeys("displayName", "registeredAt", "_links");
  }

  /** The test of the other users, below, refuses every link but self. */
  @Test
  void linksToTheLotsOfTheUser() {
    Http.Response response =
        http.get(
            profile(),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(response.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("private, no-cache");
    assertThat(JsonPath.<String>read(response.body(), "$._links['dons:lots'].href"))
        .isEqualTo(http.url(contract.path("lots", TestUsers.CAMILLE_ID)));
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$"))
        .containsOnlyKeys("displayName", "registeredAt", "_links");
  }

  @Test
  void showsTheLinkToTheLotsInThePageOfTheUser() {
    Http.Response page =
        http.get(
            profile(),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(Pages.main(page.body()))
        .contains(
            "<a href=\""
                + http.url(contract.path("lots", TestUsers.CAMILLE_ID))
                + "\">Mes lots</a>");
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  void showsNoLinkToTheLotsInThePageToAnyoneButTheUser(boolean asAnotherUser) {
    Http.Response page =
        !asAnotherUser
            ? http.get(profile(), HttpHeaders.ACCEPT, BROWSER_ACCEPT)
            : http.get(
                profile(),
                HttpHeaders.ACCEPT,
                BROWSER_ACCEPT,
                HttpHeaders.AUTHORIZATION,
                TestUsers.DOMINIQUE.basic());

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.body())
        .doesNotContain(http.url(contract.path("lots", TestUsers.CAMILLE_ID)), "Mes lots");
  }

  @Test
  void linksToTheConversationsForTheOwnerOnly() {
    Http.Response owner = profileAs(TestUsers.CAMILLE, MediaTypes.HAL_JSON_VALUE);
    Http.Response other = profileAs(TestUsers.DOMINIQUE, MediaTypes.HAL_JSON_VALUE);

    assertThat(owner.code()).isEqualTo(200);
    assertThat(owner.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(JsonPath.<String>read(owner.body(), "$._links['dons:conversations'].href"))
        .isEqualTo(http.url(contract.path("user-conversations", TestUsers.CAMILLE_ID)));
    assertThat(other.code()).isEqualTo(200);
    assertThat(JsonPath.<Map<String, Object>>read(other.body(), "$._links"))
        .containsOnlyKeys("self");
  }

  @Test
  void showsTheLinkToTheConversationsInThePageForTheOwnerOnly() {
    Http.Response owner = profileAs(TestUsers.CAMILLE, BROWSER_ACCEPT);
    Http.Response other = profileAs(TestUsers.DOMINIQUE, BROWSER_ACCEPT);

    String conversations = http.url(contract.path("user-conversations", TestUsers.CAMILLE_ID));
    assertThat(owner.code()).isEqualTo(200);
    assertThat(owner.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(Pages.main(owner.body()))
        .containsOnlyOnce("<a href=\"" + conversations + "\">Mes conversations</a>");
    assertThat(other.code()).isEqualTo(200);
    assertThat(other.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(other.body()).doesNotContain(conversations, "Mes conversations");
  }

  @ParameterizedTest
  @CsvSource({
    "favorites, Favoris",
    "searches, Recherches enregistrées",
    "notifications, Notifications"
  })
  void showsTheLinkInThePageOfTheOwner(String resource, String title) {
    Http.Response page = profileAs(TestUsers.CAMILLE, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(Pages.main(page.body()))
        .containsOnlyOnce(
            "<a href=\""
                + http.url(contract.path(resource, TestUsers.CAMILLE_ID))
                + "\">"
                + title
                + "</a>");
  }

  @Test
  void groupsTheLinksOfTheOwnerUnderAHeading() {
    Http.Response page = profileAs(TestUsers.CAMILLE, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(Pages.main(page.body()))
        .containsOnlyOnce(
            "<h2>Mon espace</h2>\n<ul role=\"list\">\n"
                + ownerItem("notifications", "Notifications")
                + ownerItem("favorites", "Favoris")
                + ownerItem("searches", "Recherches enregistrées")
                + ownerItem("lots", "Mes lots")
                + ownerItem("user-conversations", "Mes conversations")
                + "</ul>\n");
  }

  private String ownerItem(String resource, String title) {
    return "<li><a href=\""
        + http.url(contract.path(resource, TestUsers.CAMILLE_ID))
        + "\">"
        + title
        + "</a></li>\n";
  }

  @Test
  @Req("T-10")
  void namesTheSpaceOfTheOwnerInEnglish() {
    Http.Response page =
        http.get(
            profile(),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.ACCEPT_LANGUAGE,
            "en",
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("en");
    assertThat(Pages.main(page.body())).containsOnlyOnce("<h2>My space</h2>");
  }

  @Test
  void hidesTheSpaceOfTheOwnerFromAnotherReader() {
    Http.Response page = profileAs(TestUsers.DOMINIQUE, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(Pages.main(page.body())).doesNotContain("Mon espace", "<ul");
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  void showsNoLinkInThePageToAnyoneButTheOwner(boolean asAnotherUser) {
    Http.Response page =
        asAnotherUser
            ? profileAs(TestUsers.DOMINIQUE, BROWSER_ACCEPT)
            : http.get(profile(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(Pages.main(page.body())).doesNotContain("<a ");
  }

  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  @Req({"F-06", "F-10"})
  void linksNoFavoritesNorSearchesForAnyoneButTheOwner(boolean asAnotherUser) {
    Http.Response response =
        !asAnotherUser
            ? http.get(profile(), HttpHeaders.ACCEPT, MediaTypes.HAL_JSON_VALUE)
            : http.get(
                profile(),
                HttpHeaders.ACCEPT,
                MediaTypes.HAL_JSON_VALUE,
                HttpHeaders.AUTHORIZATION,
                TestUsers.DOMINIQUE.basic());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$._links"))
        .containsOnlyKeys("self");
  }

  /** The two bodies differ by a link, and a strong tag names one sequence of bytes. */
  @Test
  @Req("H-07")
  void returnsAnotherTagForTheOwnerThanForAnotherUser() {
    Http.Response owner =
        http.get(
            profile(),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());
    Http.Response other =
        http.get(
            profile(),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.DOMINIQUE.basic());

    assertThat(owner.code()).isEqualTo(200);
    assertThat(other.code()).isEqualTo(200);
    assertThat(owner.header(HttpHeaders.ETAG)).startsWith("\"");
    assertThat(other.header(HttpHeaders.ETAG)).startsWith("\"");
    assertThat(owner.header(HttpHeaders.ETAG)).isNotEqualTo(other.header(HttpHeaders.ETAG));
  }

  @ParameterizedTest
  @ValueSource(strings = {BROWSER_ACCEPT, "application/hal+json"})
  @Req("T-04")
  void setsNoCookieOnAnonymousGet(String accept) {
    Http.Response response = http.get(profile(), HttpHeaders.ACCEPT, accept);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.headerValues(HttpHeaders.SET_COOKIE)).isEmpty();
  }

  @Test
  @Req("S-03")
  void escapesTheDisplayNameInThePage() {
    Http.Response created =
        http.send(
            HttpMethod.POST,
            contract.path("users"),
            """
            {"username": "george", "displayName": "<script>alert(1)</script>",
             "password": "indiana-1832"}
            """,
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE);
    assertThat(created.code()).isEqualTo(201);
    String newProfile = URI.create(created.header(HttpHeaders.LOCATION)).getPath();

    Http.Response page = http.get(newProfile, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.body())
        .contains("<h1>&lt;script&gt;alert(1)&lt;/script&gt;</h1>")
        .doesNotContain("<script");
  }

  private List<String> tagsOfANewStart() {
    try (ConfigurableApplicationContext context =
        TestApplication.start(
            "--spring.profiles.active=test", "--server.servlet.context-path=" + contextPath())) {
      Http restarted = TestApplication.http(context);
      List<String> tags = new ArrayList<>();
      for (String accept : List.of(BROWSER_ACCEPT, MediaTypes.HAL_JSON_VALUE)) {
        tags.add(
            restarted
                .get(
                    profile(),
                    HttpHeaders.ACCEPT,
                    accept,
                    "X-Forwarded-Proto",
                    "https",
                    "X-Forwarded-Host",
                    "dons.example")
                .header(HttpHeaders.ETAG));
      }
      return tags;
    }
  }

  private void assertTheAlternatesOfThePageHalAndJson(List<String> links) {
    assertThat(links).hasSize(3);
    for (String type : List.of("text/html", "application/hal+json", "application/json")) {
      assertThat(links)
          .anySatisfy(link ->
              assertThat(link)
                  .contains(
                      "<" + http.url(profile()) + ">",
                      "rel=\"alternate\"",
                      "type=\"" + type + "\""));
    }
  }

  private Http.Response profileAs(TestUsers.Account viewer, String accept) {
    return http.get(
        profile(), HttpHeaders.ACCEPT, accept, HttpHeaders.AUTHORIZATION, viewer.basic());
  }

  private String profile() {
    return contract.path("user", TestUsers.CAMILLE_ID);
  }
}
