package fr.uca.dons.search.web;

import static fr.uca.dons.support.Refusals.assertRefused;
import static fr.uca.dons.support.Refusals.loginWithRef;
import static fr.uca.dons.support.TestSearches.CAMILLE_SEARCH_ID;
import static fr.uca.dons.support.TestSearches.DOMINIQUE_SEARCH_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.AllowHeader;
import fr.uca.dons.support.EntityTags;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.PublishedListings;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.SavedSearches;
import fr.uca.dons.support.TestSearches;
import fr.uca.dons.support.TestUsers;
import java.util.List;
import java.util.Map;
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
import org.springframework.web.util.UriComponentsBuilder;

class SearchApiTest extends FunctionalTest {

  private final SavedSearches saved = new SavedSearches();
  private final PublishedListings published = new PublishedListings();
  private TestUsers.Account publishedBy;

  @AfterEach
  void deleteSavedSearchesAndListings() {
    saved.deleteAll(http);
    published.deleteAll(http, publishedBy);
  }

  /**
   * The search starts with the other value of the switch. RFC 5789, section 2: the answer may carry
   * the tag of the patched state, so the client can send it as the precondition of its next write.
   */
  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  @Req("F-08")
  void changesNotifyWhenPatched(boolean notifies) {
    TestUsers.Registered owner = TestUsers.register(http, contract, "patcher");
    String path = saved.create(http, contract, owner, TestSearches.lampSearch(!notifies));
    String tagBefore = read(owner, path).header(HttpHeaders.ETAG);

    Http.Response patched =
        http.send(
            HttpMethod.PATCH,
            path,
            "{\"notify\": " + notifies + "}",
            HttpHeaders.CONTENT_TYPE,
            MERGE_PATCH,
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.IF_MATCH,
            tagBefore,
            HttpHeaders.AUTHORIZATION,
            owner.account().basic());

    assertThat(patched.code()).isEqualTo(200);
    assertThat(patched.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(patched.header(HttpHeaders.CONTENT_LOCATION)).isEqualTo(http.url(path));
    assertThat(patched.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(patched.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(patched.header(HttpHeaders.LINK))
        .contains("<" + http.url(path) + ">", "rel=\"alternate\"", "type=\"text/html\"");
    assertThat(JsonPath.<Boolean>read(patched.body(), "$.notify")).isEqualTo(notifies);
    assertThat(JsonPath.<String>read(patched.body(), "$.text")).isEqualTo("Lampe");
    assertThat(JsonPath.<List<String>>read(patched.body(), "$.keywords"))
        .containsExactly("lampe", "bureau");
    String tag = patched.header(HttpHeaders.ETAG);
    assertThat(tag).matches(EntityTags.STRONG).isNotEqualTo(tagBefore);
    Http.Response after = read(owner, path);
    assertThat(after.header(HttpHeaders.ETAG)).isEqualTo(tag);
    assertThat(JsonPath.<Boolean>read(after.body(), "$.notify")).isEqualTo(notifies);
  }

  /**
   * A client may send back the representation that it read. Its filters are those of the search
   * once the text is stripped as at the creation, so the search keeps its state and its tag.
   */
  @ParameterizedTest
  @ValueSource(strings = {"Lampe", "  Lampe  "})
  void acceptsReadRepresentationAsPatch(String text) {
    TestUsers.Registered owner = TestUsers.register(http, contract, "sendback");
    String path = saved.create(http, contract, owner, TestSearches.lampSearch(true));
    Http.Response before = read(owner, path);
    String tagBefore = before.header(HttpHeaders.ETAG);
    String patch = before.body().replace("\"Lampe\"", "\"" + text + "\"");
    assertThat(patch).contains("\"" + text + "\"");

    Http.Response patched =
        http.send(
            HttpMethod.PATCH,
            path,
            patch,
            HttpHeaders.CONTENT_TYPE,
            MERGE_PATCH,
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.IF_MATCH,
            tagBefore,
            HttpHeaders.AUTHORIZATION,
            owner.account().basic());

    assertThat(patched.code()).isEqualTo(200);
    assertThat(patched.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(patched.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(patched.header(HttpHeaders.CONTENT_LOCATION)).isEqualTo(http.url(path));
    assertThat(patched.header(HttpHeaders.ETAG)).isEqualTo(tagBefore);
    assertThat(JsonPath.<String>read(patched.body(), "$.text")).isEqualTo("Lampe");
    assertThat(JsonPath.<Boolean>read(patched.body(), "$.notify")).isTrue();
    assertThat(read(owner, path).header(HttpHeaders.ETAG)).isEqualTo(tagBefore);
  }

  /** RFC 9110, section 9.3.5: a 204 says that the delete succeeded and that no content follows. */
  @Test
  void returns204WhenDeleted() {
    TestUsers.Registered owner = TestUsers.register(http, contract, "deleter");
    String path = TestSearches.create(http, contract, owner, TestSearches.lampSearch(true));
    String tag = read(owner, path).header(HttpHeaders.ETAG);

    Http.Response deleted = delete(owner, path, tag, MediaType.APPLICATION_JSON_VALUE);

    assertThat(deleted.code()).isEqualTo(204);
    assertThat(deleted.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(deleted.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(deleted.headerValues(HttpHeaders.CONTENT_TYPE)).isEmpty();
    assertThat(deleted.body()).isEmpty();
    Http.Response after = read(owner, path);
    assertThat(after.code()).isEqualTo(404);
    assertThat(after.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
  }

  /** The second delete finds no search, so the lookup answers before the precondition. */
  @ParameterizedTest
  @MethodSource("errorAccepts")
  @Req({"H-01", "H-11"})
  void returns404WhenDeletedSearchIsDeletedAgain(String accept) {
    TestUsers.Registered owner = TestUsers.register(http, contract, "deletetwice");
    String path = TestSearches.create(http, contract, owner, TestSearches.lampSearch(true));
    String tag = read(owner, path).header(HttpHeaders.ETAG);
    assertThat(delete(owner, path, tag, MediaType.APPLICATION_JSON_VALUE).code()).isEqualTo(204);

    Http.Response again = delete(owner, path, tag, accept);

    assertRefused(again, accept, 404, "Non trouvé");
  }

  static Stream<String> errorAccepts() {
    return Stream.of(MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT);
  }

  /** RFC 5789, section 3.1: Accept-Patch names the patch formats that the resource takes. */
  @Test
  @Req("H-06")
  void namesMergePatchInAcceptPatchOnOptions() {
    String path = contract.path("search", TestUsers.CAMILLE_ID, CAMILLE_SEARCH_ID);

    Http.Response options = http.send(HttpMethod.OPTIONS, path, null);

    assertThat(options.code()).isEqualTo(200);
    assertThat(options.headerValues(HttpHeaders.ACCEPT_PATCH)).containsExactly(MERGE_PATCH);
    assertThat(AllowHeader.of(options))
        .containsExactly("DELETE", "GET", "HEAD", "OPTIONS", "PATCH");
    assertThat(options.body()).isEmpty();
  }

  private Http.Response delete(TestUsers.Registered owner, String path, String tag, String accept) {
    return http.send(
        HttpMethod.DELETE,
        path,
        null,
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.IF_MATCH,
        tag,
        HttpHeaders.AUTHORIZATION,
        owner.account().basic());
  }

  private Http.Response read(TestUsers.Registered owner, String path) {
    return http.get(
        path,
        HttpHeaders.ACCEPT,
        MediaTypes.HAL_JSON_VALUE,
        HttpHeaders.AUTHORIZATION,
        owner.account().basic());
  }

  @Test
  @Req({"F-06", "H-07", "H-10"})
  void returnsSearchOfOwner() {
    String path = contract.path("search", TestUsers.CAMILLE_ID, CAMILLE_SEARCH_ID);

    Http.Response response =
        http.get(
            path,
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("private, no-cache");
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(response.header(HttpHeaders.ETAG)).matches(EntityTags.STRONG);
    assertThat(response.headerValues(HttpHeaders.LINK))
        .singleElement()
        .satisfies(link ->
            assertThat(link)
                .contains("<" + http.url(path) + ">", "rel=\"alternate\"", "type=\"text/html\""));
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$"))
        .containsOnlyKeys(
            "text", "zone", "condition", "delivery", "keywords", "notify", "createdAt", "_links");
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$._links"))
        .containsOnlyKeys("self", "collection", "dons:results", "curies");
    assertThat(JsonPath.<String>read(response.body(), "$._links.self.href"))
        .isEqualTo(http.url(path));
    assertThat(JsonPath.<String>read(response.body(), "$._links.collection.href"))
        .isEqualTo(http.url(contract.path("searches", TestUsers.CAMILLE_ID)));
    assertThat(JsonPath.<String>read(response.body(), "$.text")).isEqualTo("vélo");
    assertThat(JsonPath.<String>read(response.body(), "$.zone")).isEqualTo("63");
    assertThat(JsonPath.<String>read(response.body(), "$.condition")).isNull();
    assertThat(JsonPath.<String>read(response.body(), "$.delivery")).isNull();
    assertThat(JsonPath.<List<String>>read(response.body(), "$.keywords"))
        .containsExactly("velo", "enfant");
    assertThat(JsonPath.<Boolean>read(response.body(), "$.notify")).isTrue();
    assertThat(JsonPath.<String>read(response.body(), "$.createdAt"))
        .isEqualTo("2026-05-02T08:00:00Z");
  }

  @Test
  @Req("T-09")
  void leadsToTheListingsThatMatchEachFilter() {
    TestUsers.Registered owner = TestUsers.register(http, contract, "results");
    String path =
        saved.create(
            http,
            contract,
            owner,
            """
            {"text": "Lampe", "zone": "63", "condition": "good", "delivery": "hand",
             "keywords": ["lampe", "bureau"], "notify": false}
            """);
    String listing =
        published.publish(
            http,
            contract,
            owner.account(),
            """
            {"title": "Lampe de bureau", "description": "Elle marche.", "condition": "good",
             "zone": "63", "delivery": "hand", "keywords": ["lampe", "bureau"]}
            """);
    publishedBy = owner.account();

    String results = JsonPath.read(read(owner, path).body(), "$._links['dons:results'].href");
    Http.Response found = http.get(results, HttpHeaders.ACCEPT, MediaTypes.HAL_JSON_VALUE);

    assertThat(results)
        .isEqualTo(
            UriComponentsBuilder.fromUriString(http.url(contract.path("listings")))
                .query("q=Lampe&zone=63&keyword=lampe&keyword=bureau&condition=good&delivery=hand")
                .toUriString());
    assertThat(found.code()).isEqualTo(200);
    assertThat(found.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(JsonPath.<List<String>>read(found.body(), "$._embedded.item[*]._links.self.href"))
        .contains(listing);
  }

  @Test
  @Req("T-09")
  void linksEachSearchOfThePageToItsCollectionAndItsResults() {
    TestUsers.Registered owner = TestUsers.register(http, contract, "itemlinks");
    saved.create(http, contract, owner, TestSearches.lampSearch(true));
    String collection = contract.path("searches", owner.id());

    Http.Response page = read(owner, collection);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(
            JsonPath.<List<String>>read(page.body(), "$._embedded.item[*]._links.collection.href"))
        .containsExactly(http.url(collection));
    assertThat(
            JsonPath.<List<String>>read(
                page.body(), "$._embedded.item[*]._links['dons:results'].href"))
        .containsExactly(
            UriComponentsBuilder.fromUriString(http.url(contract.path("listings")))
                .query("q=Lampe&zone=63&keyword=lampe&keyword=bureau")
                .toUriString());
    assertThat(JsonPath.<List<String>>read(page.body(), "$..curies[*].name"))
        .containsExactly("dons");
  }

  /**
   * The filters of a saved search are fixed after its creation, so the edit template offers the
   * notify switch alone. HAL-FORMS writes no target when it is the self link.
   */
  @Test
  @Req({"F-08", "T-09"})
  void returnsSearchWithTemplates() {
    String path = contract.path("search", TestUsers.CAMILLE_ID, CAMILLE_SEARCH_ID);

    Http.Response response =
        http.get(
            path,
            HttpHeaders.ACCEPT,
            API_ACCEPT,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_FORMS_JSON)).isTrue();
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("private, no-cache");
    assertThat(response.header(HttpHeaders.ETAG)).matches(EntityTags.STRONG);
    assertThat(JsonPath.<Boolean>read(response.body(), "$.notify")).isTrue();
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$._templates"))
        .containsOnlyKeys("default", "delete");
    assertThat(JsonPath.<String>read(response.body(), "$._templates.default.method"))
        .isEqualTo("PATCH");
    assertThat(JsonPath.<String>read(response.body(), "$._templates.default.contentType"))
        .isEqualTo(MERGE_PATCH);
    assertThat(
            JsonPath.<List<String>>read(response.body(), "$._templates.default.properties[*].name"))
        .containsExactly("notify");
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$._templates.default"))
        .doesNotContainKey("target");
    assertThat(JsonPath.<String>read(response.body(), "$._templates.delete.method"))
        .isEqualTo("DELETE");
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$._templates.delete"))
        .doesNotContainKey("target");
  }

  /** RFC 9110, section 15.4.5: a 304 carries the headers that a 200 would have sent. */
  @ParameterizedTest
  @MethodSource("representations")
  @Req("H-08")
  void returns304WithHeadersOfTheOkWhenTagIsCurrent(String accept) {
    String path = contract.path("search", TestUsers.CAMILLE_ID, CAMILLE_SEARCH_ID);
    Http.Response ok =
        http.get(
            path, HttpHeaders.ACCEPT, accept, HttpHeaders.AUTHORIZATION, TestUsers.CAMILLE.basic());

    Http.Response notModified =
        http.get(
            path,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic(),
            HttpHeaders.IF_NONE_MATCH,
            ok.header(HttpHeaders.ETAG));

    assertThat(notModified.code()).isEqualTo(304);
    for (String name :
        List.of(
            HttpHeaders.ETAG,
            HttpHeaders.CACHE_CONTROL,
            HttpHeaders.CONTENT_LANGUAGE,
            HttpHeaders.LINK,
            HttpHeaders.VARY)) {
      assertThat(notModified.headerValues(name)).as(name).isEqualTo(ok.headerValues(name));
    }
    assertThat(notModified.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("private, no-cache");
    assertThat(notModified.body()).isEmpty();
  }

  static Stream<String> representations() {
    return Stream.of(MediaTypes.HAL_JSON_VALUE, MediaType.TEXT_HTML_VALUE);
  }

  /**
   * The owner of the path is the reader in no case: another user reads the path of Camille; Camille
   * reads the search of another user under her own path; the id names no search.
   */
  static Stream<Arguments> searchesOfAnotherOrUnknown() {
    return Stream.of(MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT)
        .flatMap(accept ->
            Stream.of(
                arguments("path of another user", TestUsers.DOMINIQUE, CAMILLE_SEARCH_ID, accept),
                arguments("search of another user", TestUsers.CAMILLE, DOMINIQUE_SEARCH_ID, accept),
                arguments(
                    "unknown id",
                    TestUsers.CAMILLE,
                    "00000000-0000-4000-8000-000000000000",
                    accept)));
  }

  @ParameterizedTest(name = "{0}, {3}")
  @MethodSource("searchesOfAnotherOrUnknown")
  @Req({"H-11", "H-12", "H-13"})
  void returns404WhenSearchIsNotTheReaders(
      String name, TestUsers.Account reader, String searchId, String accept) {
    Http.Response refused =
        http.get(
            contract.path("search", TestUsers.CAMILLE_ID, searchId),
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.AUTHORIZATION,
            reader.basic());

    assertRefused(refused, accept, 404, "Non trouvé");
    assertThat(refused.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(refused.body()).doesNotContain("vélo");
  }

  @Test
  @Req({"H-12", "H-13"})
  void returns401WhenReaderHasNoCredentials() {
    Http.Response refused =
        http.get(
            contract.path("search", TestUsers.CAMILLE_ID, CAMILLE_SEARCH_ID),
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
    String path = contract.path("search", TestUsers.CAMILLE_ID, CAMILLE_SEARCH_ID);

    Http.Response answer = http.get(path, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.header(HttpHeaders.LOCATION))
        .isEqualTo(loginWithRef(http.url(contract.path("login")), path));
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.headerValues(HttpHeaders.WWW_AUTHENTICATE)).isEmpty();
    assertThat(answer.body()).isEmpty();
  }
}
