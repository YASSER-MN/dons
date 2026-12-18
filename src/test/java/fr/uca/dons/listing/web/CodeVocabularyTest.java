package fr.uca.dons.listing.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.Contract;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Pages;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestUsers;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponentsBuilder;

class CodeVocabularyTest extends FunctionalTest {

  /**
   * A list of codes: its two contract rows with the path of each, its French title, its codes in
   * order with their French labels, and a value that matches the path pattern of a code but is no
   * code of the list.
   */
  record Vocabulary(
      String list,
      String item,
      Function<Contract, String> listPath,
      BiFunction<Contract, String, String> itemPath,
      String title,
      List<String> codes,
      List<String> labels,
      String unknownCode) {

    @Override
    public String toString() {
      return list;
    }
  }

  static Stream<Vocabulary> vocabularies() {
    return Stream.of(
        new Vocabulary(
            "zones",
            "zone",
            contract -> contract.path("zones"),
            (contract, code) -> contract.path("zone", code),
            "Zones",
            List.of("03", "15", "43", "63"),
            List.of("Allier (03)", "Cantal (15)", "Haute-Loire (43)", "Puy-de-Dôme (63)"),
            "99"),
        new Vocabulary(
            "conditions",
            "condition",
            contract -> contract.path("conditions"),
            (contract, code) -> contract.path("condition", code),
            "États",
            List.of("new", "very-good", "good", "fair", "for-parts"),
            List.of("Neuf", "Très bon état", "Bon état", "État correct", "Pour pièces"),
            "broken"),
        new Vocabulary(
            "deliveries",
            "delivery",
            contract -> contract.path("deliveries"),
            (contract, code) -> contract.path("delivery", code),
            "Modes de remise",
            List.of("hand", "shipping"),
            List.of("Remise en main propre uniquement", "Envoi possible"),
            "by-drone"));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("vocabularies")
  @Req({"F-04", "T-08"})
  void returnsTheCodesInHalWithTheirLabelAndLink(Vocabulary vocabulary) {
    Http.Response response =
        http.get(
            vocabulary.listPath().apply(contract), HttpHeaders.ACCEPT, MediaTypes.HAL_JSON_VALUE);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$"))
        .containsOnlyKeys("_embedded", "_links");
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$._links"))
        .containsOnlyKeys("self");
    assertThat(JsonPath.<String>read(response.body(), "$._links.self.href"))
        .isEqualTo(http.url(vocabulary.listPath().apply(contract)));
    assertThat(JsonPath.<List<String>>read(response.body(), "$._embedded.item[*].code"))
        .containsExactlyElementsOf(vocabulary.codes());
    assertThat(JsonPath.<List<String>>read(response.body(), "$._embedded.item[*].label"))
        .containsExactlyElementsOf(vocabulary.labels());
    assertThat(JsonPath.<List<String>>read(response.body(), "$._embedded.item[*]._links.self.href"))
        .containsExactlyElementsOf(
            vocabulary.codes().stream()
                .map(code -> http.url(vocabulary.itemPath().apply(contract, code)))
                .toList());
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("vocabularies")
  @Req({"F-04", "T-09"})
  void returnsACodeWithItsCollectionAndItsListingsLink(Vocabulary vocabulary) {
    String code = vocabulary.codes().getLast();
    String filtered = listingsWith(vocabulary, code);

    Http.Response response =
        http.get(
            vocabulary.itemPath().apply(contract, code),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(JsonPath.<String>read(response.body(), "$.code")).isEqualTo(code);
    assertThat(JsonPath.<String>read(response.body(), "$.label"))
        .isEqualTo(vocabulary.labels().getLast());
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$._links"))
        .containsOnlyKeys("self", "collection", "dons:listings", "curies");
    assertThat(JsonPath.<String>read(response.body(), "$._links.self.href"))
        .isEqualTo(http.url(vocabulary.itemPath().apply(contract, code)));
    assertThat(JsonPath.<String>read(response.body(), "$._links.collection.href"))
        .isEqualTo(http.url(vocabulary.listPath().apply(contract)));
    String listings = JsonPath.read(response.body(), "$._links['dons:listings'].href");
    assertThat(listings).isEqualTo(filtered);

    Http.Response page = http.get(listings, HttpHeaders.ACCEPT, MediaTypes.HAL_JSON_VALUE);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(JsonPath.<String>read(page.body(), "$._links.self.href")).isEqualTo(filtered);
  }

  private String listingsWith(Vocabulary vocabulary, String code) {
    return UriComponentsBuilder.fromUriString(http.url(contract.path("listings")))
        .queryParam(vocabulary.item(), code)
        .toUriString();
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("vocabularies")
  @Req({"H-11", "H-13"})
  void returns404InBothFormatsForAnUnknownCode(Vocabulary vocabulary) {
    String path = vocabulary.itemPath().apply(contract, vocabulary.unknownCode());

    Http.Response api = http.get(path);
    Http.Response browser = http.get(path, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(api.code()).isEqualTo(404);
    assertThat(api.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON)).isTrue();
    assertThat(api.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(api.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(JsonPath.<Integer>read(api.body(), "$.status")).isEqualTo(404);
    assertThat(JsonPath.<String>read(api.body(), "$.title")).isEqualTo("Non trouvé");

    assertThat(browser.code()).isEqualTo(404);
    assertThat(browser.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(browser.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(browser.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(browser.body()).contains("<h1>Non trouvé</h1>");
  }

  /**
   * Each vocabulary, as the list and as its first code, in each format, with the start of the tag
   * that the contract gives it: weak for an HTML page, strong for JSON.
   */
  static Stream<Arguments> representations() {
    return vocabularies()
        .flatMap(vocabulary ->
            Stream.of(
                arguments(vocabulary, vocabulary.list(), MediaTypes.HAL_JSON_VALUE, "\"0-"),
                arguments(vocabulary, vocabulary.list(), BROWSER_ACCEPT, "W/\"0-"),
                arguments(vocabulary, vocabulary.item(), MediaTypes.HAL_JSON_VALUE, "\"0-"),
                arguments(vocabulary, vocabulary.item(), BROWSER_ACCEPT, "W/\"0-")));
  }

  @ParameterizedTest(name = "{0} {1} {2}")
  @MethodSource("representations")
  @Req({"H-07", "H-08"})
  void returns304WithEtagCacheControlAndVaryWhenTagIsCurrent(
      Vocabulary vocabulary, String row, String accept, String tagStart) {
    String path =
        row.equals(vocabulary.list())
            ? vocabulary.listPath().apply(contract)
            : vocabulary.itemPath().apply(contract, vocabulary.codes().getFirst());
    Http.Response first = http.get(path, HttpHeaders.ACCEPT, accept);
    String tag = first.header(HttpHeaders.ETAG);

    Http.Response second =
        http.get(path, HttpHeaders.ACCEPT, accept, HttpHeaders.IF_NONE_MATCH, tag);

    assertThat(first.code()).isEqualTo(200);
    assertThat(tag).startsWith(tagStart);
    assertThat(first.headerValues(HttpHeaders.LAST_MODIFIED)).isEmpty();
    assertThat(second.code()).isEqualTo(304);
    assertThat(second.body()).isEmpty();
    assertThat(second.headerValues(HttpHeaders.ETAG)).containsExactly(tag);
    assertThat(second.headerValues(HttpHeaders.LAST_MODIFIED)).isEmpty();
    assertThat(second.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("public, max-age=86400");
    assertThat(second.headerValues(HttpHeaders.VARY)).containsExactly(Http.VARY);
    assertThat(second.headerValues(HttpHeaders.CONTENT_LANGUAGE)).containsExactly("fr");
    assertThat(second.headerValues(HttpHeaders.LINK))
        .isEqualTo(first.headerValues(HttpHeaders.LINK))
        .hasSize(1);
  }

  static Stream<Arguments> audiences() {
    return vocabularies()
        .flatMap(vocabulary ->
            Stream.of(
                arguments(vocabulary, "none", "public, max-age=86400"),
                arguments(vocabulary, "basic", "private, no-cache"),
                arguments(vocabulary, "cookie", "private, no-cache")));
  }

  @ParameterizedTest(name = "{0} {1}")
  @MethodSource("audiences")
  @Req({"H-07", "H-10"})
  void returnsTheCachePolicyOfEachAudience(
      Vocabulary vocabulary, String credentials, String policy) {
    List<String> headers = new ArrayList<>(List.of(HttpHeaders.ACCEPT, MediaTypes.HAL_JSON_VALUE));
    switch (credentials) {
      case "basic" -> headers.addAll(List.of(HttpHeaders.AUTHORIZATION, TestUsers.CAMILLE.basic()));
      case "cookie" ->
          headers.addAll(
              List.of(
                  HttpHeaders.COOKIE,
                  TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE))));
      default -> {}
    }

    Http.Response response =
        http.get(vocabulary.listPath().apply(contract), headers.toArray(String[]::new));

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly(policy);
    assertThat(response.headerValues(HttpHeaders.VARY)).containsExactly(Http.VARY);
    assertThat(JsonPath.<List<String>>read(response.body(), "$._embedded.item[*].code"))
        .isEqualTo(vocabulary.codes());
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("vocabularies")
  @Req("H-05")
  void returns406WhenOnlyHalFormsIsAcceptable(Vocabulary vocabulary) {
    String path = vocabulary.itemPath().apply(contract, vocabulary.codes().getFirst());

    Http.Response response = http.get(path, HttpHeaders.ACCEPT, MediaTypes.HAL_FORMS_JSON_VALUE);

    assertThat(response.code()).isEqualTo(406);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(JsonPath.<Integer>read(response.body(), "$.status")).isEqualTo(406);
    List<String> links = response.headerValues(HttpHeaders.LINK);
    assertThat(links).hasSize(3);
    for (String type :
        List.of(
            MediaType.TEXT_HTML_VALUE,
            MediaTypes.HAL_JSON_VALUE,
            MediaType.APPLICATION_JSON_VALUE)) {
      assertThat(links)
          .anySatisfy(link ->
              assertThat(link)
                  .contains(
                      "<" + http.url(path) + ">", "rel=\"alternate\"", "type=\"" + type + "\""));
    }
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("vocabularies")
  @Req({"F-04", "T-07"})
  void returnsThePageOfTheCodesForABrowser(Vocabulary vocabulary) {
    String list = http.url(vocabulary.listPath().apply(contract));

    Http.Response response =
        http.get(vocabulary.listPath().apply(contract), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(response.header(HttpHeaders.LINK))
        .contains(
            "<" + list + ">", "rel=\"alternate\"", "type=\"" + MediaTypes.HAL_JSON_VALUE + "\"");
    assertThat(response.body())
        .contains("<html lang=\"fr\">", "<h1>" + vocabulary.title() + "</h1>")
        .containsOnlyOnce("<h1>")
        .contains("<link rel=\"alternate\" type=\"application/hal+json\" href=\"" + list + "\">")
        .containsSubsequence(
            IntStream.range(0, vocabulary.codes().size())
                .mapToObj(index ->
                    "<li><a href=\""
                        + http.url(
                            vocabulary.itemPath().apply(contract, vocabulary.codes().get(index)))
                        + "\">"
                        + vocabulary.labels().get(index)
                        + "</a></li>")
                .toList());
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("vocabularies")
  void holdsTheLinkToTheListingsAsTheOnlyAction(Vocabulary vocabulary) {
    String code = vocabulary.codes().getFirst();

    Http.Response page =
        http.get(vocabulary.itemPath().apply(contract, code), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(Pages.actions(page.body()))
        .containsExactly(
            "<p><a href=\""
                + listingsWith(vocabulary, code).replace("=", "&#x3D;")
                + "\">Voir les annonces correspondantes</a></p>");
  }
}
