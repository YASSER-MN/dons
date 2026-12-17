package fr.uca.dons.listing.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.Alternates;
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
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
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
            "id",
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
            "id",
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

  /** The body that creates a lot names each listing by this id. */
  @Test
  void carriesTheIdOfTheListing() {
    Http.Response response = http.get(bicycle(), HttpHeaders.ACCEPT, MediaTypes.HAL_JSON_VALUE);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$"))
        .containsEntry("id", TestListings.BICYCLE_ID);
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

  /**
   * In HAL-FORMS a template with no {@code target} acts on the URL of the document. The donor has
   * not saved the listing, so the favourite template comes after the edit templates.
   */
  @Test
  @Req({"F-13", "F-10", "H-10", "T-09"})
  void returnsTheEditAndTheFavoriteTemplatesToTheDonor() {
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
        .containsOnlyKeys("default", "patch", "delete", "favorite");
    assertThat(JsonPath.<String>read(donor.body(), "$._templates.default.method")).isEqualTo("PUT");
    assertThat(JsonPath.<String>read(donor.body(), "$._templates.default.contentType"))
        .isEqualTo("application/json");
    assertThat(JsonPath.<Map<String, Object>>read(donor.body(), "$._templates.default"))
        .doesNotContainKey("target");
    assertThat(JsonPath.<String>read(donor.body(), "$._templates.patch.method")).isEqualTo("PATCH");
    assertThat(JsonPath.<String>read(donor.body(), "$._templates.patch.contentType"))
        .isEqualTo(MERGE_PATCH);
    assertThat(JsonPath.<Map<String, Object>>read(donor.body(), "$._templates.patch"))
        .doesNotContainKey("target");
    assertThat(JsonPath.<List<String>>read(donor.body(), "$._templates.patch.properties[*].name"))
        .containsExactlyInAnyOrder(
            "title", "description", "condition", "zone", "delivery", "keywords", "given");
    assertThat(
            JsonPath.<List<Object>>read(
                donor.body(), "$._templates.patch.properties[?(@.required == true)]"))
        .as("a merge patch names only the members that change")
        .isEmpty();
    assertThat(JsonPath.<String>read(donor.body(), "$._templates.delete.method"))
        .isEqualTo("DELETE");
    assertThat(JsonPath.<Map<String, Object>>read(donor.body(), "$._templates.delete"))
        .doesNotContainKey("target");
    assertThat(JsonPath.<Map<String, Object>>read(donor.body(), "$._templates.favorite"))
        .containsOnly(
            Map.entry("method", "PUT"),
            Map.entry(
                "target",
                http.url(contract.path("favorite", TestUsers.CAMILLE_ID, TestListings.BICYCLE_ID))),
            Map.entry("properties", List.of()));
  }

  /**
   * A template is an action of the current state: PUT and PATCH answer 409 on a given listing, so
   * of the edit templates only the delete stays, and HAL-FORMS names the first template {@code
   * default}. A given listing can still become a favourite.
   */
  @Test
  @Req({"F-13", "F-10", "H-10", "T-09"})
  void returnsTheDeleteAndTheFavoriteTemplatesToTheDonorOfAGivenListing() {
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
        .containsOnlyKeys("default", "favorite");
    assertThat(JsonPath.<Map<String, Object>>read(donor.body(), "$._templates.default"))
        .containsOnly(Map.entry("method", "DELETE"), Map.entry("properties", List.of()));
    assertThat(JsonPath.<String>read(donor.body(), "$._templates.favorite.method"))
        .isEqualTo("PUT");
  }

  /** An anonymous client, or a user who is not the donor and already keeps the listing. */
  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  @Req({"F-13", "H-10", "T-09"})
  void returnsNoTemplateToAVisitorWhoHasNoActionOnTheListing(boolean keepsIt) {
    Http.Response response = keepsIt ? readSavedListing("*/*") : read(Visitor.ANONYMOUS, "*/*");

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$"))
        .doesNotContainKey("_templates");
  }

  @Test
  @Req("F-10")
  void linksTheFavoriteWhenTheListingIsAFavorite() {
    Http.Response response = readSavedListing(MediaTypes.HAL_JSON_VALUE);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(response.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("private, no-cache");
    assertThat(JsonPath.<String>read(response.body(), "$._links['dons:favorite'].href"))
        .isEqualTo(
            http.url(contract.path("favorite", TestUsers.CAMILLE_ID, TestListings.PERCENT_ID)));
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$"))
        .doesNotContainKey("_templates");
  }

  /**
   * The favourite does not exist yet, so a link to it would answer 404; the template names the PUT
   * that creates it (RFC 9110, section 9.3.4). HAL-FORMS names the only template {@code default}.
   */
  @Test
  @Req({"F-10", "T-09"})
  void returnsTheFavoriteTemplateWhenTheListingIsNotAFavorite() {
    Http.Response response = read(Visitor.OTHER_USER, MediaTypes.HAL_FORMS_JSON_VALUE);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_FORMS_JSON)).isTrue();
    assertThat(response.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("private, no-cache");
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$._links"))
        .containsOnlyKeys("self", "author", "collection");
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$._templates"))
        .containsOnlyKeys("default");
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$._templates.default"))
        .containsOnly(
            Map.entry("method", "PUT"),
            Map.entry(
                "target",
                http.url(
                    contract.path("favorite", TestUsers.DOMINIQUE_ID, TestListings.BICYCLE_ID))),
            Map.entry("properties", List.of()));
  }

  @Test
  @Req({"T-08", "H-10"})
  void namesHalFormsInTheAlternateOfThePageWhenTheListingIsNotAFavorite() {
    Http.Response page = read(Visitor.OTHER_USER, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("private, no-cache");
    assertTheAlternates(
        page.headerValues(HttpHeaders.LINK), List.of("application/prs.hal-forms+json"));
    assertThat(page.body())
        .containsOnlyOnce("<link rel=\"alternate\"")
        .contains(
            "<link rel=\"alternate\" type=\"application/prs.hal-forms+json\" href=\""
                + http.url(bicycle())
                + "\">");
  }

  /** The favourite changes the representation but not the listing, so no date can validate it. */
  @ParameterizedTest
  @MethodSource("eachFormatWithTheStartOfItsTag")
  @Req({"H-07", "H-10"})
  void sendsNoLastModifiedToAnAuthenticatedUser(String accept, String tagStart) {
    Http.Response response = read(Visitor.OTHER_USER, accept);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("private, no-cache");
    assertThat(response.header(HttpHeaders.ETAG)).startsWith(tagStart);
    assertThat(response.headerValues(HttpHeaders.VARY)).containsExactly(Http.VARY);
    assertThat(response.headerValues(HttpHeaders.LAST_MODIFIED)).isEmpty();
  }

  static Stream<Arguments> eachFormatWithTheStartOfItsTag() {
    return Stream.of(
        Arguments.of(MediaTypes.HAL_JSON_VALUE, "\""), Arguments.of(BROWSER_ACCEPT, "W/\""));
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaTypes.HAL_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"H-08", "H-10"})
  void returns304WithTheHeadersOfThe200ToAnAuthenticatedUserWhenTheTagIsCurrent(String accept) {
    Http.Response first = read(Visitor.OTHER_USER, accept);

    Http.Response second =
        http.get(
            bicycle(),
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.IF_NONE_MATCH,
            first.header(HttpHeaders.ETAG),
            HttpHeaders.AUTHORIZATION,
            TestUsers.DOMINIQUE.basic());

    assertThat(first.code()).isEqualTo(200);
    assertThat(second.code()).isEqualTo(304);
    assertThat(second.header(HttpHeaders.ETAG)).isEqualTo(first.header(HttpHeaders.ETAG));
    assertThat(second.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("private, no-cache");
    assertThat(second.headerValues(HttpHeaders.VARY)).containsExactly(Http.VARY);
    assertThat(second.headerValues(HttpHeaders.LAST_MODIFIED)).isEmpty();
    assertThat(second.body()).isEmpty();
  }

  @Test
  @Req("H-07")
  void returnsAnotherTagWhenTheListingBecomesAFavorite() {
    String favorite = contract.path("favorite", TestUsers.DOMINIQUE_ID, TestListings.BICYCLE_ID);
    Http.Response before = read(Visitor.OTHER_USER, MediaTypes.HAL_JSON_VALUE);
    try {
      Http.Response added =
          http.send(
              HttpMethod.PUT, favorite, "", HttpHeaders.AUTHORIZATION, TestUsers.DOMINIQUE.basic());
      Http.Response after =
          http.get(
              bicycle(),
              HttpHeaders.ACCEPT,
              MediaTypes.HAL_JSON_VALUE,
              HttpHeaders.IF_NONE_MATCH,
              before.header(HttpHeaders.ETAG),
              HttpHeaders.AUTHORIZATION,
              TestUsers.DOMINIQUE.basic());

      assertThat(before.code()).isEqualTo(200);
      assertThat(added.code()).isEqualTo(201);
      assertThat(after.code()).isEqualTo(200);
      assertThat(after.header(HttpHeaders.ETAG)).isNotEqualTo(before.header(HttpHeaders.ETAG));
      assertThat(JsonPath.<String>read(after.body(), "$._links['dons:favorite'].href"))
          .isEqualTo(http.url(favorite));
    } finally {
      http.send(
          HttpMethod.DELETE, favorite, "", HttpHeaders.AUTHORIZATION, TestUsers.DOMINIQUE.basic());
    }
  }

  @Test
  @Req("F-10")
  void linksNoFavoriteForAnAnonymousClient() {
    Http.Response response = read(Visitor.ANONYMOUS, MediaTypes.HAL_JSON_VALUE);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$._links"))
        .containsOnlyKeys("self", "author", "collection");
  }

  /** The two bodies differ by a link, and a strong tag names one sequence of bytes. */
  @Test
  @Req("H-07")
  void returnsAnotherTagForAnAuthenticatedUserThanForAnAnonymousClient() {
    Http.Response user = read(Visitor.OTHER_USER, MediaTypes.HAL_JSON_VALUE);
    Http.Response anonymous = read(Visitor.ANONYMOUS, MediaTypes.HAL_JSON_VALUE);

    assertThat(user.code()).isEqualTo(200);
    assertThat(anonymous.code()).isEqualTo(200);
    assertThat(user.header(HttpHeaders.ETAG)).startsWith("\"");
    assertThat(anonymous.header(HttpHeaders.ETAG)).startsWith("\"");
    assertThat(user.header(HttpHeaders.ETAG)).isNotEqualTo(anonymous.header(HttpHeaders.ETAG));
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

  /**
   * HAL-FORMS exists only for a user with a template: the donor, or a user who does not keep the
   * listing. camille keeps the listing of the percent sign, of another donor.
   */
  @ParameterizedTest
  @MethodSource("requestsWithNoActionOnTheListingWithNoAcceptAndWithAWildcard")
  @Req({"T-08", "H-10"})
  void returnsHalWhenTheUserHasNoActionOnTheListing(boolean keepsIt, List<String> accept) {
    String listing = keepsIt ? contract.path("listing", TestListings.PERCENT_ID) : bicycle();
    List<String> headers =
        keepsIt
            ? Stream.concat(
                    accept.stream(),
                    Stream.of(HttpHeaders.AUTHORIZATION, TestUsers.CAMILLE.basic()))
                .toList()
            : accept;
    Http.Response response = http.get(listing, headers.toArray(String[]::new));

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$"))
        .doesNotContainKey("_templates");
    assertThat(JsonPath.<String>read(response.body(), "$._links.self.href"))
        .isEqualTo(http.url(listing));
  }

  static Stream<Arguments> requestsWithNoActionOnTheListingWithNoAcceptAndWithAWildcard() {
    return Stream.of(
        Arguments.of(false, List.of()),
        Arguments.of(false, List.of(HttpHeaders.ACCEPT, "*/*")),
        Arguments.of(true, List.of()),
        Arguments.of(true, List.of(HttpHeaders.ACCEPT, "*/*")));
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

  /** An anonymous client, or a user who is not the donor and already keeps the listing. */
  @ParameterizedTest
  @ValueSource(booleans = {false, true})
  @Req({"T-08", "H-05", "H-10"})
  void namesHalInTheAlternateOfThePageForAVisitorWhoHasNoActionOnTheListing(boolean keepsIt) {
    String listing = keepsIt ? contract.path("listing", TestListings.PERCENT_ID) : bicycle();
    Http.Response page =
        keepsIt ? readSavedListing(BROWSER_ACCEPT) : read(Visitor.ANONYMOUS, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    Alternates.assertTheAlternates(
        http.url(listing), page.headerValues(HttpHeaders.LINK), List.of("application/hal+json"));
    assertThat(page.body())
        .containsOnlyOnce("<link rel=\"alternate\"")
        .contains(
            "<link rel=\"alternate\" type=\"application/hal+json\" href=\""
                + http.url(listing)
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
    Alternates.assertTheAlternates(http.url(bicycle()), links, types);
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

  /** Camille is not the donor of this listing and keeps it as a favourite. */
  private Http.Response readSavedListing(String accept) {
    return http.get(
        contract.path("listing", TestListings.PERCENT_ID),
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.AUTHORIZATION,
        TestUsers.CAMILLE.basic());
  }

  private String bicycle() {
    return contract.path("listing", TestListings.BICYCLE_ID);
  }
}
