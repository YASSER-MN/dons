package fr.uca.dons.listing.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestUsers;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class ListingRepresentationTest extends FunctionalTest {

  /** The donor has templates, so HAL-FORMS exists for the donor and a wildcard resolves to it. */
  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"*/*", "image/avif,image/webp,*/*"})
  @Req({"T-08", "F-02"})
  void returnsHalFormsWithTheCodesTheKeywordsAndTheLinksToTheDonor(String accept) {
    Http.Response response =
        accept == null
            ? http.get(bicycle(), HttpHeaders.AUTHORIZATION, TestUsers.CAMILLE.basic())
            : http.get(
                bicycle(),
                HttpHeaders.ACCEPT,
                accept,
                HttpHeaders.AUTHORIZATION,
                TestUsers.CAMILLE.basic());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_FORMS_JSON)).isTrue();
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(response.header(HttpHeaders.ETAG)).startsWith("\"");
    assertThat(response.header(HttpHeaders.LINK))
        .contains("<" + http.url(bicycle()) + ">", "rel=\"alternate\"", "type=\"text/html\"");
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$"))
        .containsOnlyKeys(
            "title",
            "description",
            "condition",
            "zone",
            "delivery",
            "keywords",
            "publishedAt",
            "given",
            "_links",
            "_templates");
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$._links"))
        .containsOnlyKeys("self", "author", "collection");
    assertThat(JsonPath.<String>read(response.body(), "$._links.self.href"))
        .isEqualTo(http.url(bicycle()));
    assertThat(JsonPath.<String>read(response.body(), "$._links.author.href"))
        .isEqualTo(http.url(contract.path("user", TestUsers.CAMILLE_ID)));
    assertThat(JsonPath.<String>read(response.body(), "$.title")).isEqualTo("Vélo de ville");
    assertThat(JsonPath.<String>read(response.body(), "$.description"))
        .isEqualTo("Un vélo de ville à trois vitesses, pneus neufs.");
    assertThat(JsonPath.<String>read(response.body(), "$.condition")).isEqualTo("good");
    assertThat(JsonPath.<String>read(response.body(), "$.zone")).isEqualTo("63");
    assertThat(JsonPath.<String>read(response.body(), "$.delivery")).isEqualTo("hand");
    assertThat(JsonPath.<List<String>>read(response.body(), "$.keywords"))
        .containsExactly("velo", "cadre-acier", "ville");
    assertThat(JsonPath.<String>read(response.body(), "$.publishedAt"))
        .isEqualTo("2026-03-02T09:15:00Z");
    assertThat(JsonPath.<Boolean>read(response.body(), "$.given")).isFalse();
  }

  /** Even the donor, who has templates, gets none in HAL or in plain JSON. */
  @ParameterizedTest
  @ValueSource(
      strings = {"application/hal+json", "application/json", "application/json, */*;q=0.5"})
  @Req({"T-08", "F-02"})
  void returnsHalWithNoTemplatesWhenAcceptIsJsonOrHal(String accept) {
    MediaType expected =
        accept.startsWith(MediaTypes.HAL_JSON_VALUE)
            ? MediaTypes.HAL_JSON
            : MediaType.APPLICATION_JSON;

    Http.Response response =
        http.get(
            bicycle(),
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(expected)).isTrue();
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(response.header(HttpHeaders.ETAG)).startsWith("\"");
    assertThat(response.header(HttpHeaders.LINK))
        .contains("<" + http.url(bicycle()) + ">", "rel=\"alternate\"", "type=\"text/html\"");
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$"))
        .containsOnlyKeys(
            "title",
            "description",
            "condition",
            "zone",
            "delivery",
            "keywords",
            "publishedAt",
            "given",
            "_links");
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$._links"))
        .containsOnlyKeys("self", "author", "collection");
    assertThat(JsonPath.<String>read(response.body(), "$._links.self.href"))
        .isEqualTo(http.url(bicycle()));
    assertThat(JsonPath.<String>read(response.body(), "$._links.author.href"))
        .isEqualTo(http.url(contract.path("user", TestUsers.CAMILLE_ID)));
    assertThat(JsonPath.<String>read(response.body(), "$.title")).isEqualTo("Vélo de ville");
    assertThat(JsonPath.<String>read(response.body(), "$.description"))
        .isEqualTo("Un vélo de ville à trois vitesses, pneus neufs.");
    assertThat(JsonPath.<String>read(response.body(), "$.condition")).isEqualTo("good");
    assertThat(JsonPath.<String>read(response.body(), "$.zone")).isEqualTo("63");
    assertThat(JsonPath.<String>read(response.body(), "$.delivery")).isEqualTo("hand");
    assertThat(JsonPath.<List<String>>read(response.body(), "$.keywords"))
        .containsExactly("velo", "cadre-acier", "ville");
    assertThat(JsonPath.<String>read(response.body(), "$.publishedAt"))
        .isEqualTo("2026-03-02T09:15:00Z");
    assertThat(JsonPath.<Boolean>read(response.body(), "$.given")).isFalse();
  }

  @Test
  @Req("T-09")
  void linksTheListingToItsCollectionInHal() {
    Http.Response response = http.get(bicycle(), HttpHeaders.ACCEPT, MediaTypes.HAL_JSON_VALUE);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(JsonPath.<String>read(response.body(), "$._links.collection.href"))
        .isEqualTo(http.url(contract.path("listings")));
  }

  @Test
  @Req("T-09")
  void linksTheListingToItsCollectionOnThePage() {
    Http.Response response = http.get(bicycle(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.body())
        .containsOnlyOnce("rel=\"collection\"")
        .contains("<a rel=\"collection\" href=\"" + http.url(contract.path("listings")) + "\">");
  }

  /** A visitor who is not the donor of the listing. */
  enum Visitor {
    OTHER_USER,
    ANONYMOUS
  }

  /** In HAL-FORMS a template with no {@code target} acts on the URL of the document. */
  @Test
  @Req({"F-13", "H-10", "T-09"})
  void returnsTheEditTemplatesToTheDonor() {
    Http.Response donor =
        http.get(
            bicycle(),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_FORMS_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(donor.code()).isEqualTo(200);
    assertThat(donor.contentType().equalsTypeAndSubtype(MediaTypes.HAL_FORMS_JSON)).isTrue();
    assertThat(donor.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(JsonPath.<Map<String, Object>>read(donor.body(), "$._templates"))
        .containsOnlyKeys("default", "delete");
    assertThat(JsonPath.<String>read(donor.body(), "$._templates.default.method")).isEqualTo("PUT");
    assertThat(JsonPath.<String>read(donor.body(), "$._templates.default.contentType"))
        .isEqualTo("application/json");
    assertThat(JsonPath.<Map<String, Object>>read(donor.body(), "$._templates.default"))
        .doesNotContainKey("target");
    assertThat(JsonPath.<String>read(donor.body(), "$._templates.delete.method"))
        .isEqualTo("DELETE");
    assertThat(JsonPath.<Map<String, Object>>read(donor.body(), "$._templates.delete"))
        .doesNotContainKey("target");
  }

  /**
   * A template is an action of the current state: PUT and PATCH answer 409 on a given listing, so
   * only the delete template stays, and HAL-FORMS names the first template {@code default}.
   */
  @Test
  @Req({"F-13", "H-10", "T-09"})
  void returnsOnlyTheDeleteTemplateToTheDonorOfAGivenListing() {
    String lamp = contract.path("listing", TestListings.LAMP_ID);

    Http.Response donor =
        http.get(
            lamp,
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_FORMS_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(donor.code()).isEqualTo(200);
    assertThat(donor.contentType().equalsTypeAndSubtype(MediaTypes.HAL_FORMS_JSON)).isTrue();
    assertThat(donor.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(JsonPath.<Boolean>read(donor.body(), "$.given")).isTrue();
    assertThat(JsonPath.<Map<String, Object>>read(donor.body(), "$._templates"))
        .containsOnlyKeys("default");
    assertThat(JsonPath.<Map<String, Object>>read(donor.body(), "$._templates.default"))
        .containsOnly(Map.entry("method", "DELETE"), Map.entry("properties", List.of()));
  }

  @ParameterizedTest
  @EnumSource(Visitor.class)
  @Req({"F-13", "H-10", "T-09"})
  void returnsNoTemplateToAVisitorWhoIsNotTheDonor(Visitor visitor) {
    Http.Response response = read(visitor, "*/*");

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$"))
        .doesNotContainKey("_templates");
  }

  static Stream<Arguments> frenchOptionsOfEachListProperty() {
    return Stream.of(
        Arguments.of(
            "condition",
            List.of(
                option("new", "Neuf"),
                option("very-good", "Très bon état"),
                option("good", "Bon état"),
                option("fair", "État correct"),
                option("for-parts", "Pour pièces"))),
        Arguments.of(
            "zone",
            List.of(
                option("03", "Allier (03)"),
                option("15", "Cantal (15)"),
                option("43", "Haute-Loire (43)"),
                option("63", "Puy-de-Dôme (63)"))),
        Arguments.of(
            "delivery",
            List.of(
                option("hand", "Remise en main propre uniquement"),
                option("shipping", "Envoi possible"))));
  }

  @ParameterizedTest
  @MethodSource("frenchOptionsOfEachListProperty")
  @Req({"T-09", "F-02"})
  void returnsTheCodesOfEachListPropertyAsOptionsOfTheTemplate(
      String property, List<Map<String, String>> options) {
    Http.Response response =
        http.get(
            bicycle(),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_FORMS_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_FORMS_JSON)).isTrue();
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(inlineOptions(response, property)).containsExactly(options);
  }

  static Stream<Arguments> englishOptionsOfEachListProperty() {
    return Stream.of(
        Arguments.of(
            "condition",
            List.of(
                option("new", "New"),
                option("very-good", "Very good"),
                option("good", "Good"),
                option("fair", "Fair"),
                option("for-parts", "For parts"))),
        Arguments.of(
            "zone",
            List.of(
                option("03", "Allier (03)"),
                option("15", "Cantal (15)"),
                option("43", "Haute-Loire (43)"),
                option("63", "Puy-de-Dôme (63)"))),
        Arguments.of(
            "delivery",
            List.of(
                option("hand", "Hand delivery only"), option("shipping", "Shipping possible"))));
  }

  @ParameterizedTest
  @MethodSource("englishOptionsOfEachListProperty")
  @Req({"T-09", "T-10"})
  void returnsTheLabelsOfTheOptionsInEnglish(String property, List<Map<String, String>> options) {
    Http.Response response =
        http.get(
            bicycle(),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_FORMS_JSON_VALUE,
            HttpHeaders.ACCEPT_LANGUAGE,
            "en",
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_FORMS_JSON)).isTrue();
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("en");
    assertThat(inlineOptions(response, property)).containsExactly(options);
  }

  /** HAL-FORMS exists only for the donor, who alone has templates. */
  @ParameterizedTest
  @MethodSource("anonymousAndNonDonorRequestsWithNoAcceptAndWithAWildcard")
  @Req({"T-08", "H-10"})
  void returnsHalWhenTheUserIsNotTheDonor(List<String> headers) {
    Http.Response response = http.get(bicycle(), headers.toArray(String[]::new));

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$"))
        .doesNotContainKey("_templates");
    assertThat(JsonPath.<String>read(response.body(), "$._links.self.href"))
        .isEqualTo(http.url(bicycle()));
  }

  static Stream<List<String>> anonymousAndNonDonorRequestsWithNoAcceptAndWithAWildcard() {
    return Stream.of(
        List.of(),
        List.of(HttpHeaders.ACCEPT, "*/*"),
        List.of(HttpHeaders.AUTHORIZATION, TestUsers.DOMINIQUE.basic()),
        List.of(HttpHeaders.ACCEPT, "*/*", HttpHeaders.AUTHORIZATION, TestUsers.DOMINIQUE.basic()));
  }

  @Test
  @Req({"H-05", "T-08"})
  void returns406WithTheAlternatesOfThisUserWhenOnlyHalFormsIsAcceptable() {
    Http.Response response =
        http.get(bicycle(), HttpHeaders.ACCEPT, MediaTypes.HAL_FORMS_JSON_VALUE);

    assertThat(response.code()).isEqualTo(406);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(JsonPath.<Integer>read(response.body(), "$.status")).isEqualTo(406);
    assertTheAlternates(
        response.headerValues(HttpHeaders.LINK),
        List.of("text/html", "application/hal+json", "application/json"));
  }

  @Test
  @Req({"T-08", "H-05", "H-10"})
  void namesHalFormsInTheAlternateOfThePageForTheDonor() {
    Http.Response donor =
        http.get(
            bicycle(),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(donor.code()).isEqualTo(200);
    assertThat(donor.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertTheAlternates(
        donor.headerValues(HttpHeaders.LINK), List.of("application/prs.hal-forms+json"));
    assertThat(donor.body())
        .containsOnlyOnce("<link rel=\"alternate\"")
        .contains(
            "<link rel=\"alternate\" type=\"application/prs.hal-forms+json\" href=\""
                + http.url(bicycle())
                + "\">");
  }

  @ParameterizedTest
  @EnumSource(Visitor.class)
  @Req({"T-08", "H-05", "H-10"})
  void namesHalInTheAlternateOfThePageForAVisitorWhoIsNotTheDonor(Visitor visitor) {
    Http.Response page = read(visitor, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertTheAlternates(page.headerValues(HttpHeaders.LINK), List.of("application/hal+json"));
    assertThat(page.body())
        .containsOnlyOnce("<link rel=\"alternate\"")
        .contains(
            "<link rel=\"alternate\" type=\"application/hal+json\" href=\""
                + http.url(bicycle())
                + "\">");
  }

  /**
   * Spring MVC refuses the request before the handler knows the user, so the alternates are the
   * representations of the mapping, HAL-FORMS included.
   */
  @Test
  @Req("H-05")
  void returns406WithOneLinkAlternateForEachRepresentationWhenAcceptIsXml() {
    Http.Response response =
        http.get(bicycle(), HttpHeaders.ACCEPT, MediaType.APPLICATION_XML_VALUE);

    assertThat(response.code()).isEqualTo(406);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(JsonPath.<Integer>read(response.body(), "$.status")).isEqualTo(406);
    assertTheAlternates(
        response.headerValues(HttpHeaders.LINK),
        List.of(
            "text/html",
            "application/prs.hal-forms+json",
            "application/hal+json",
            "application/json"));
  }

  @ParameterizedTest
  @ValueSource(strings = {BROWSER_ACCEPT, "application/hal+json", "application/json"})
  @Req({"H-07", "H-01"})
  void returnsHeadersOfGetAndNoBodyOnHead(String accept) {
    Http.Response get = http.get(bicycle(), HttpHeaders.ACCEPT, accept);
    Http.Response head = http.head(bicycle(), HttpHeaders.ACCEPT, accept);

    assertThat(get.code()).isEqualTo(200);
    assertThat(head.code()).isEqualTo(200);
    assertThat(head.body()).isEmpty();
    for (String name :
        List.of(
            HttpHeaders.CONTENT_TYPE,
            HttpHeaders.ETAG,
            HttpHeaders.LAST_MODIFIED,
            HttpHeaders.CACHE_CONTROL,
            HttpHeaders.CONTENT_LANGUAGE,
            HttpHeaders.LINK,
            HttpHeaders.VARY)) {
      assertThat(head.headerValues(name)).as(name).isEqualTo(get.headerValues(name));
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {BROWSER_ACCEPT, "application/hal+json"})
  @Req({"H-07", "H-10"})
  void returnsThePublicPolicyWithNoCredentialsAndThePrivateOneWithCredentials(String accept) {
    Http.Response anonymous = http.get(bicycle(), HttpHeaders.ACCEPT, accept);
    Http.Response authenticated =
        http.get(
            bicycle(),
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.AUTHORIZATION,
            TestUsers.DOMINIQUE.basic());

    assertThat(anonymous.code()).isEqualTo(200);
    assertThat(anonymous.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("public, max-age=60, s-maxage=60");
    assertThat(authenticated.code()).isEqualTo(200);
    assertThat(authenticated.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("private, no-cache");
  }

  @ParameterizedTest
  @ValueSource(strings = {BROWSER_ACCEPT, "application/hal+json"})
  @Req("T-04")
  void setsNoCookieOnAnonymousGet(String accept) {
    Http.Response response = http.get(bicycle(), HttpHeaders.ACCEPT, accept);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.headerValues(HttpHeaders.SET_COOKIE)).isEmpty();
  }

  private void assertTheAlternates(List<String> links, List<String> types) {
    assertThat(links).hasSize(types.size());
    for (String type : types) {
      assertThat(links)
          .anySatisfy(link ->
              assertThat(link)
                  .contains(
                      "<" + http.url(bicycle()) + ">",
                      "rel=\"alternate\"",
                      "type=\"" + type + "\""));
    }
  }

  private static Map<String, String> option(String value, String prompt) {
    return Map.of("value", value, "prompt", prompt);
  }

  /** The filter of JsonPath gives one list for each matching property. */
  private static List<Object> inlineOptions(Http.Response response, String property) {
    return JsonPath.read(
        response.body(),
        "$._templates.default.properties[?(@.name == '" + property + "')].options.inline");
  }

  private Http.Response read(Visitor visitor, String accept) {
    return switch (visitor) {
      case OTHER_USER ->
          http.get(
              bicycle(),
              HttpHeaders.ACCEPT,
              accept,
              HttpHeaders.AUTHORIZATION,
              TestUsers.DOMINIQUE.basic());
      case ANONYMOUS -> http.get(bicycle(), HttpHeaders.ACCEPT, accept);
    };
  }

  private String bicycle() {
    return contract.path("listing", TestListings.BICYCLE_ID);
  }
}
