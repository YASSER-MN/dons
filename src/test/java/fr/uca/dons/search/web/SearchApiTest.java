package fr.uca.dons.search.web;

import static fr.uca.dons.support.Refusals.assertRefused;
import static fr.uca.dons.support.TestSearches.CAMILLE_SEARCH_ID;
import static fr.uca.dons.support.TestSearches.DOMINIQUE_SEARCH_ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestUsers;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponentsBuilder;

class SearchApiTest extends FunctionalTest {

  /** RFC 9110, section 8.8.3: a strong entity tag is a quoted string with no `W/` prefix. */
  private static final Pattern STRONG_TAG = Pattern.compile("\"[^\"]+\"");

  /** A client that prefers HAL-FORMS gets HAL while the search carries no template for it. */
  @Test
  @Req({"F-06", "H-07", "H-10"})
  void returnsSearchOfOwner() {
    String path = contract.path("search", TestUsers.CAMILLE_ID, CAMILLE_SEARCH_ID);

    Http.Response response =
        http.get(
            path,
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_FORMS_JSON_VALUE + ", " + MediaTypes.HAL_JSON_VALUE + ";q=0.9",
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("private, no-cache");
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(response.header(HttpHeaders.ETAG)).matches(STRONG_TAG);
    assertThat(response.headerValues(HttpHeaders.LINK))
        .singleElement()
        .satisfies(link ->
            assertThat(link)
                .contains("<" + http.url(path) + ">", "rel=\"alternate\"", "type=\"text/html\""));
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$"))
        .containsOnlyKeys(
            "text", "zone", "condition", "delivery", "keywords", "notify", "createdAt", "_links");
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$._links"))
        .containsOnlyKeys("self");
    assertThat(JsonPath.<String>read(response.body(), "$._links.self.href"))
        .isEqualTo(http.url(path));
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
        .isEqualTo(
            UriComponentsBuilder.fromUriString(http.url(contract.path("login")))
                .queryParam("ref", URLEncoder.encode(path, StandardCharsets.UTF_8))
                .build(true)
                .toUriString());
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.headerValues(HttpHeaders.WWW_AUTHENTICATE)).isEmpty();
    assertThat(answer.body()).isEmpty();
  }
}
