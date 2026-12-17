package fr.uca.dons.listing.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestUsers;
import java.util.ArrayList;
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
import tools.jackson.databind.node.JsonNodeFactory;

class ListingPatchTest extends FunctionalTest {

  /** RFC 7396, section 4: the media type of a merge patch document. */
  private static final String MERGE_PATCH = "application/merge-patch+json";

  /**
   * RFC 5789, section 2: the answer to a PATCH may carry the entity tag of the patched state, so
   * the client can send it as the precondition of its next write.
   */
  @Test
  @Req({"F-13", "H-07"})
  void returns200WithTheNewRepresentationAndTheNewTag() {
    String tagBefore = currentTag();

    Http.Response response =
        patch("{\"title\": \"Chaise pliante, modifiée par patch\"}", tagBefore);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_JSON)).isTrue();
    assertThat(response.header(HttpHeaders.CONTENT_LOCATION)).isEqualTo(http.url(edited()));
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(response.header(HttpHeaders.LINK))
        .contains("<" + http.url(edited()) + ">", "rel=\"alternate\"", "type=\"text/html\"");
    assertThat(JsonPath.<String>read(response.body(), "$.title"))
        .isEqualTo("Chaise pliante, modifiée par patch");
    String tag = response.header(HttpHeaders.ETAG);
    assertThat(tag).startsWith("\"").isNotEqualTo(tagBefore);
    assertThat(tag).isEqualTo(currentTag());
  }

  /** Only the donor gets a 200, and the donor's representation holds the edit templates. */
  @ParameterizedTest
  @NullSource
  @ValueSource(strings = "*/*")
  @Req("T-08")
  void returnsHalFormsWithTheEditTemplatesWhenAcceptIsMissingOrWildcard(String accept) {
    List<String> headers =
        new ArrayList<>(
            List.of(
                HttpHeaders.CONTENT_TYPE,
                MERGE_PATCH,
                HttpHeaders.IF_MATCH,
                "*",
                HttpHeaders.AUTHORIZATION,
                TestUsers.CAMILLE.basic()));
    if (accept != null) {
      headers.addAll(List.of(HttpHeaders.ACCEPT, accept));
    }

    Http.Response response =
        http.send(
            HttpMethod.PATCH,
            edited(),
            "{\"title\": \"Chaise pliante, patch avec ses formulaires\"}",
            headers.toArray(String[]::new));

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_FORMS_JSON)).isTrue();
    assertThat(response.header(HttpHeaders.CONTENT_LOCATION)).isEqualTo(http.url(edited()));
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(JsonPath.<String>read(response.body(), "$.title"))
        .isEqualTo("Chaise pliante, patch avec ses formulaires");
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$._templates"))
        .containsOnlyKeys("default", "delete", "favorite");
    Http.Response read =
        http.get(
            edited(),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_FORMS_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());
    assertThat(response.header(HttpHeaders.ETAG)).isEqualTo(read.header(HttpHeaders.ETAG));
  }

  /**
   * A template is an action of the current state, and PUT and PATCH answer 409 once it is given.
   */
  @Test
  @Req({"F-13", "T-09"})
  void returnsTheDeleteAndTheFavoriteTemplatesWhenThePatchMarksTheListingGiven() {
    String toGive = contract.path("listing", TestListings.HAL_FORMS_TO_GIVE_BY_PATCH_ID);

    Http.Response response =
        http.send(
            HttpMethod.PATCH,
            toGive,
            "{\"given\": true}",
            HttpHeaders.CONTENT_TYPE,
            MERGE_PATCH,
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_FORMS_JSON_VALUE,
            HttpHeaders.IF_MATCH,
            "*",
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_FORMS_JSON)).isTrue();
    assertThat(response.header(HttpHeaders.CONTENT_LOCATION)).isEqualTo(http.url(toGive));
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(response.header(HttpHeaders.ETAG)).startsWith("\"");
    assertThat(JsonPath.<Boolean>read(response.body(), "$.given")).isTrue();
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$._templates"))
        .containsOnlyKeys("default", "favorite");
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$._templates.default"))
        .containsOnly(Map.entry("method", "DELETE"), Map.entry("properties", List.of()));
    assertThat(JsonPath.<String>read(response.body(), "$._templates.favorite.method"))
        .isEqualTo("PUT");
  }

  /** RFC 7396, section 1: a member that the patch does not name keeps its value. */
  @Test
  @Req("F-13")
  void keepsTheMembersThatThePatchLeavesOut() {
    String before = currentState();

    Http.Response response =
        patch("{\"title\": \"Chaise pliante, seul le titre change\"}", currentTag());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CONTENT_LOCATION)).isEqualTo(http.url(edited()));
    assertThat(JsonPath.<String>read(response.body(), "$.title"))
        .isEqualTo("Chaise pliante, seul le titre change");
    for (String member :
        List.of(
            "description", "condition", "zone", "delivery", "keywords", "given", "publishedAt")) {
      assertThat(JsonPath.<Object>read(response.body(), "$." + member))
          .as(member)
          .isEqualTo(JsonPath.read(before, "$." + member));
    }
  }

  @Test
  @Req("F-02")
  void acceptsTabAndLineBreaksInDescription() {
    String description = "Assise en hêtre.\tPliante.\r\nVernie en 2020.\nSans défaut.";
    String stored = "Assise en hêtre.\tPliante.\nVernie en 2020.\nSans défaut.";

    Http.Response response =
        patch(
            JsonNodeFactory.instance.objectNode().put("description", description).toString(),
            currentTag());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CONTENT_LOCATION)).isEqualTo(http.url(edited()));
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(JsonPath.<String>read(response.body(), "$.description")).isEqualTo(stored);
    assertThat(JsonPath.<String>read(currentState(), "$.description")).isEqualTo(stored);
  }

  @Test
  @Req("F-02")
  void storesOneLineFeedForEachBrowserLineBreak() {
    Http.Response response =
        patch(
            "{\"description\": \"Assise refaite.\\r\\nVernie.\\r\\n\\r\\nSans défaut.\"}",
            currentTag());

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CONTENT_LOCATION)).isEqualTo(http.url(edited()));
    assertThat(JsonPath.<String>read(response.body(), "$.description"))
        .isEqualTo("Assise refaite.\nVernie.\n\nSans défaut.");
  }

  @Test
  @Req("F-02")
  void returns422WhenDescriptionHoldsBellCharacter() {
    String stateBefore = currentState();

    Http.Response refused =
        patch(
            JsonNodeFactory.instance
                .objectNode()
                .put("description", "Assise en hêtre" + Character.toString(0x07) + " pliante.")
                .toString(),
            currentTag());

    assertThat(refused.code()).isEqualTo(422);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.CONTENT_LOCATION)).isEmpty();
    assertThat(refused.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].pointer"))
        .containsExactly("#/description");
    assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].detail"))
        .containsExactly(
            "La description ne contient aucun caractère invalide, ni caractère de contrôle autre"
                + " que la tabulation et le retour à la ligne.");
    assertThat(currentState()).isEqualTo(stateBefore);
  }

  /** RFC 7396, section 2: a value that is not an object, an array included, replaces the target. */
  @Test
  @Req("F-13")
  void replacesTheKeywordsAsAWhole() {
    Http.Response first = patch("{\"keywords\": [\"chaise\", \"pliante\"]}", currentTag());
    assertThat(first.code()).isEqualTo(200);

    Http.Response response = patch("{\"keywords\": [\"hetre\"]}", first.header(HttpHeaders.ETAG));

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CONTENT_LOCATION)).isEqualTo(http.url(edited()));
    assertThat(JsonPath.<List<String>>read(response.body(), "$.keywords")).containsExactly("hetre");
    assertThat(JsonPath.<List<String>>read(currentState(), "$.keywords")).containsExactly("hetre");
  }

  static Stream<Arguments> removedMembers() {
    return Stream.of(
        arguments("title", MediaType.APPLICATION_JSON_VALUE),
        arguments("description", MediaType.APPLICATION_JSON_VALUE),
        arguments("condition", MediaType.APPLICATION_JSON_VALUE),
        arguments("zone", MediaType.APPLICATION_JSON_VALUE),
        arguments("delivery", MediaType.APPLICATION_JSON_VALUE),
        arguments("keywords", MediaType.APPLICATION_JSON_VALUE),
        arguments("given", MediaType.APPLICATION_JSON_VALUE),
        arguments("zone", BROWSER_ACCEPT));
  }

  /** RFC 7396, section 1: a null value removes the member, and every member is required. */
  @ParameterizedTest(name = "{0}, {1}")
  @MethodSource("removedMembers")
  @Req("F-13")
  void returns422WhenThePatchRemovesARequiredMember(String member, String accept) {
    String before = currentState();

    Http.Response refused =
        http.send(
            HttpMethod.PATCH,
            edited(),
            JsonNodeFactory.instance.objectNode().putNull(member).toString(),
            HttpHeaders.CONTENT_TYPE,
            MERGE_PATCH,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.IF_MATCH,
            currentTag(),
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(refused.code()).isEqualTo(422);
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.CONTENT_LOCATION)).isEmpty();
    assertThat(refused.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(refused.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    if (BROWSER_ACCEPT.equals(accept)) {
      assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
      assertThat(refused.body()).contains("<h1>Contenu non traitable</h1>");
    } else {
      assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
          .isTrue();
      assertThat(JsonPath.<Integer>read(refused.body(), "$.status")).isEqualTo(422);
      assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].pointer"))
          .containsExactly("#/" + member);
    }
    assertThat(currentState()).isEqualTo(before);
  }

  @Test
  @Req("H-05")
  void returns406AndChangesNothingWhenAcceptIsHtml() {
    String before = currentState();

    Http.Response refused =
        http.send(
            HttpMethod.PATCH,
            edited(),
            "{\"title\": \"Chaise pliante, refusée en HTML\"}",
            HttpHeaders.CONTENT_TYPE,
            MERGE_PATCH,
            HttpHeaders.ACCEPT,
            MediaType.TEXT_HTML_VALUE,
            HttpHeaders.IF_MATCH,
            "*",
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(refused.code()).isEqualTo(406);
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.CONTENT_LOCATION)).isEmpty();
    assertThat(refused.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(refused.body()).contains("<h1>Non acceptable</h1>");
    List<String> links = refused.headerValues(HttpHeaders.LINK);
    assertThat(links).hasSize(3);
    for (String type :
        List.of("application/prs.hal-forms+json", "application/hal+json", "application/json")) {
      assertThat(links)
          .anySatisfy(link ->
              assertThat(link)
                  .contains(
                      "<" + http.url(edited()) + ">",
                      "rel=\"alternate\"",
                      "type=\"" + type + "\""));
    }
    assertThat(currentState()).isEqualTo(before);
  }

  /** RFC 5789, section 2.2: a 415 to a PATCH names the patch formats in Accept-Patch. */
  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"H-06", "H-13"})
  void returns415WithAcceptPatchAndChangesNothingWhenTheBodyIsJson(String accept) {
    String before = currentState();

    Http.Response refused =
        http.send(
            HttpMethod.PATCH,
            edited(),
            "{\"title\": \"Chaise pliante, envoyée en JSON\"}",
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.IF_MATCH,
            "*",
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(refused.code()).isEqualTo(415);
    assertThat(refused.headerValues(HttpHeaders.ACCEPT_PATCH)).containsExactly(MERGE_PATCH);
    assertThat(refused.headerValues(HttpHeaders.ACCEPT)).containsExactly(MERGE_PATCH);
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.CONTENT_LOCATION)).isEmpty();
    assertThat(refused.headerValues(HttpHeaders.CONTENT_LANGUAGE)).containsExactly("fr");
    if (BROWSER_ACCEPT.equals(accept)) {
      assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
      assertThat(refused.body()).contains("<h1>Type de média non pris en charge</h1>");
    } else {
      assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
          .isTrue();
      assertThat(JsonPath.<Integer>read(refused.body(), "$.status")).isEqualTo(415);
    }
    assertThat(currentState()).isEqualTo(before);
  }

  static Stream<Arguments> patchesThatAreNotObjects() {
    return Stream.of(
        arguments("[]", MediaType.APPLICATION_JSON_VALUE),
        arguments("\"Chaise pliante\"", MediaType.APPLICATION_JSON_VALUE),
        arguments("42", MediaType.APPLICATION_JSON_VALUE),
        arguments("null", MediaType.APPLICATION_JSON_VALUE),
        arguments("[]", BROWSER_ACCEPT));
  }

  /**
   * RFC 7396, section 2: a patch that is not an object replaces the whole target, and a listing is
   * an object.
   */
  @ParameterizedTest(name = "{0}, {1}")
  @MethodSource("patchesThatAreNotObjects")
  @Req("H-13")
  void returns400WhenThePatchIsNotAnObject(String body, String accept) {
    String before = currentState();

    Http.Response refused = patchWithTheCurrentTag(body, accept);

    assertBadRequest(refused, accept);
    assertThat(currentState()).isEqualTo(before);
  }

  static Stream<Arguments> membersOfAnotherJsonType() {
    return Stream.of(
        arguments("{\"given\": \"oui\"}", MediaType.APPLICATION_JSON_VALUE),
        arguments("{\"title\": [\"Chaise pliante\"]}", MediaType.APPLICATION_JSON_VALUE),
        arguments("{\"keywords\": {\"mot\": \"chaise\"}}", MediaType.APPLICATION_JSON_VALUE),
        arguments("{\"given\": \"oui\"}", BROWSER_ACCEPT));
  }

  /**
   * As for a PUT, a member of the wrong JSON type makes a body that does not read as the input
   * (400), not an input that breaks a rule (422).
   */
  @ParameterizedTest(name = "{0}, {1}")
  @MethodSource("membersOfAnotherJsonType")
  @Req("H-13")
  void returns400WhenAPatchedMemberHasAnotherJsonType(String body, String accept) {
    String before = currentState();

    Http.Response refused = patchWithTheCurrentTag(body, accept);

    assertBadRequest(refused, accept);
    assertThat(currentState()).isEqualTo(before);
  }

  private Http.Response patchWithTheCurrentTag(String body, String accept) {
    return http.send(
        HttpMethod.PATCH,
        edited(),
        body,
        HttpHeaders.CONTENT_TYPE,
        MERGE_PATCH,
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.IF_MATCH,
        currentTag(),
        HttpHeaders.AUTHORIZATION,
        TestUsers.CAMILLE.basic());
  }

  private static void assertBadRequest(Http.Response refused, String accept) {
    assertThat(refused.code()).isEqualTo(400);
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.CONTENT_LOCATION)).isEmpty();
    assertThat(refused.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    if (BROWSER_ACCEPT.equals(accept)) {
      assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
      assertThat(refused.body()).contains("<h1>Requête incorrecte</h1>");
    } else {
      assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
          .isTrue();
      assertThat(JsonPath.<Integer>read(refused.body(), "$.status")).isEqualTo(400);
      assertThat(JsonPath.<String>read(refused.body(), "$.title")).isEqualTo("Requête incorrecte");
    }
    assertThat(refused.body()).doesNotContain("Exception");
  }

  private Http.Response patch(String body, String ifMatch) {
    return http.send(
        HttpMethod.PATCH,
        edited(),
        body,
        HttpHeaders.CONTENT_TYPE,
        MERGE_PATCH,
        HttpHeaders.ACCEPT,
        MediaType.APPLICATION_JSON_VALUE,
        HttpHeaders.IF_MATCH,
        ifMatch,
        HttpHeaders.AUTHORIZATION,
        TestUsers.CAMILLE.basic());
  }

  private String currentTag() {
    Http.Response read =
        http.get(
            edited(),
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());
    assertThat(read.code()).isEqualTo(200);
    return read.header(HttpHeaders.ETAG);
  }

  private String currentState() {
    Http.Response read = http.get(edited(), HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
    assertThat(read.code()).isEqualTo(200);
    return read.body();
  }

  private String edited() {
    return contract.path("listing", TestListings.EDITED_ID);
  }
}
