package fr.uca.dons.social.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.EntityTags;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.PublishedListings;
import fr.uca.dons.support.Refusals;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestLots;
import fr.uca.dons.support.TestUsers;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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

/**
 * A lot that a test creates holds listings of a donor registered for the test, so the lots of the
 * fixture users do not change. The listings are deleted after the test; the lots stay, empty.
 */
class LotsApiTest extends FunctionalTest {

  private final PublishedListings published = new PublishedListings();
  private TestUsers.Registered donor;

  @BeforeEach
  void registerDonor() {
    donor = TestUsers.register(http, contract, "lotdonor");
  }

  @AfterEach
  void deletePublishedListings() {
    published.deleteAll(http, donor.account());
  }

  @Test
  @Req("F-11")
  void returns201WithAnOfferWhenTheDonorCreatesTheLot() {
    String plates = publish("Assiettes");
    String glasses = publish("Verres");

    Http.Response answer = create(donor, plates, glasses);

    assertThat(answer.code()).isEqualTo(201);
    String location = answer.header(HttpHeaders.LOCATION);
    assertThat(lastSegment(location)).matches("[0-9a-f-]{36}");
    assertThat(location).isEqualTo(http.url(contract.path("lot", lastSegment(location))));
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(answer.header(HttpHeaders.ETAG)).matches(EntityTags.STRONG);
    assertThat(JsonPath.<String>read(answer.body(), "$._links.self.href")).isEqualTo(location);
    assertThat(JsonPath.<String>read(answer.body(), "$.kind")).isEqualTo("offer");
    assertThat(JsonPath.<List<String>>read(answer.body(), "$._embedded.item[*].title"))
        .containsExactlyInAnyOrder("Assiettes", "Verres");
    assertThat(JsonPath.<List<Boolean>>read(answer.body(), "$._embedded.item[*].given"))
        .containsExactly(false, false);
    assertThat(JsonPath.<List<String>>read(answer.body(), "$._embedded.item[*]._links.self.href"))
        .containsExactlyInAnyOrder(plates, glasses);
  }

  @Test
  @Req("F-11")
  void returns201WithARequestWhenATakerCreatesTheLot() {
    TestUsers.Registered taker = TestUsers.register(http, contract, "taker");
    String plates = publish("Assiettes");
    String glasses = publish("Verres");

    Http.Response answer = create(taker, plates, glasses);

    assertThat(answer.code()).isEqualTo(201);
    assertThat(JsonPath.<String>read(answer.body(), "$.kind")).isEqualTo("request");
    assertThat(JsonPath.<String>read(answer.body(), "$._links.author.href"))
        .isEqualTo(http.url(contract.path("user", donor.id())));
    assertThat(JsonPath.<List<String>>read(answer.body(), "$._embedded.item[*]._links.self.href"))
        .containsExactlyInAnyOrder(plates, glasses);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("F-11")
  void returns409WithAProblemTypeWhenTheListingsHaveTwoDonors(String accept) {
    Http.Response refused =
        postThatCreatesNothing(
            TestUsers.CAMILLE, accept, listings(TestListings.BICYCLE_ID, TestListings.MARKUP_ID));

    Refusals.assertConflictOfType(
        refused,
        accept,
        http.url(contract.path("problem", "other-donor")),
        "Annonce d'un autre donateur");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  void returns409WithAProblemTypeWhenAListingIsGiven(String accept) {
    Http.Response refused =
        postThatCreatesNothing(
            TestUsers.CAMILLE, accept, listings(TestListings.BICYCLE_ID, TestListings.LAMP_ID));

    Refusals.assertConflictOfType(
        refused, accept, http.url(contract.path("problem", "given-listing")), "Annonce donnée");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
  }

  static Stream<Arguments> bodiesWithANumberOfListingsOutOfBounds() {
    String tooMany =
        listings(Collections.nCopies(51, TestListings.BICYCLE_ID).toArray(String[]::new));
    return Stream.of(MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT)
        .flatMap(accept ->
            Stream.of(
                arguments(accept, "{}", "La liste des annonces est obligatoire."),
                arguments(accept, listings(), "Un lot se crée avec 1 à 50 annonces."),
                arguments(accept, tooMany, "Un lot se crée avec 1 à 50 annonces.")));
  }

  @ParameterizedTest
  @MethodSource("bodiesWithANumberOfListingsOutOfBounds")
  void returns422WhenTheNumberOfListingsIsOutOfBounds(String accept, String body, String detail) {
    Http.Response refused = postThatCreatesNothing(TestUsers.CAMILLE, accept, body);

    assertInvalid(refused, accept, "#/listings", detail);
  }

  static Stream<Arguments> entriesThatNameNoListing() {
    return Stream.of(MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT)
        .flatMap(accept ->
            Stream.of(
                arguments(accept, "\"" + TestListings.NO_SUCH_ID + "\""),
                arguments(accept, "\"" + TestListings.DELETED_ID + "\""),
                arguments(accept, "null")));
  }

  @ParameterizedTest
  @MethodSource("entriesThatNameNoListing")
  void returns422WithAPointerToTheEntryThatNamesNoListing(String accept, String entry) {
    String body = "{\"listings\": [\"" + TestListings.BICYCLE_ID + "\", " + entry + "]}";

    Http.Response refused = postThatCreatesNothing(TestUsers.CAMILLE, accept, body);

    assertInvalid(refused, accept, "#/listings/1", "Aucune annonce n'a cet identifiant.");
  }

  private static void assertInvalid(
      Http.Response refused, String accept, String pointer, String detail) {
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    if (BROWSER_ACCEPT.equals(accept)) {
      Refusals.assertRefused(refused, accept, 422, "Contenu non traitable");
    } else {
      Refusals.assertRefused(refused, accept, 422, "Requête invalide");
      assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].pointer"))
          .containsExactly(pointer);
      assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].detail"))
          .containsExactly(detail);
    }
  }

  @Test
  void groupsAListingOnceWhenTheBodyRepeatsIt() {
    String plates = publish("Assiettes");

    Http.Response answer = create(donor, plates, plates);

    assertThat(answer.code()).isEqualTo(201);
    assertThat(JsonPath.<List<String>>read(answer.body(), "$._embedded.item[*].title"))
        .containsExactly("Assiettes");
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  void returns400WhenAnEntryIsNoId(String accept) {
    Http.Response refused = postThatCreatesNothing(TestUsers.CAMILLE, accept, listings("bicycle"));

    Refusals.assertRefused(refused, accept, 400, "Requête incorrecte");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"H-11", "H-12"})
  void returns404WhenThePathNamesAnotherUser(String accept) {
    Http.Response refused =
        postThatCreatesNothing(TestUsers.DOMINIQUE, accept, listings(TestListings.BICYCLE_ID));

    Refusals.assertRefused(refused, accept, 404, "Non trouvé");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
  }

  /** The created lot carries no template, so the POST offers no HAL-FORMS alternate. */
  @Test
  @Req("H-05")
  void returns406AndCreatesNothingWhenAcceptIsRefused() {
    Http.Response refused =
        postThatCreatesNothing(
            TestUsers.CAMILLE, MediaType.TEXT_HTML_VALUE, listings(TestListings.BICYCLE_ID));

    Refusals.assertRefused(refused, BROWSER_ACCEPT, 406, "Non acceptable");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    List<String> links = refused.headerValues(HttpHeaders.LINK);
    assertThat(links).hasSize(2);
    for (String type : List.of(MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE)) {
      assertThat(links)
          .anySatisfy(link ->
              assertThat(link)
                  .contains(
                      "<" + http.url(contract.path("lots", TestUsers.CAMILLE_ID)) + ">",
                      "rel=\"alternate\"",
                      "type=\"" + type + "\""));
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("H-06")
  void returns415AndCreatesNothingWhenMediaTypeIsWrong(String accept) {
    List<String> before = urlsOfTheLotsOfCamille();

    Http.Response refused =
        http.send(
            HttpMethod.POST,
            contract.path("lots", TestUsers.CAMILLE_ID),
            "<lot><listing>" + TestListings.BICYCLE_ID + "</listing></lot>",
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_XML_VALUE,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    Refusals.assertRefused(refused, accept, 415, "Type de média non pris en charge");
    assertThat(refused.headerValues(HttpHeaders.ACCEPT))
        .containsExactly(MediaType.APPLICATION_JSON_VALUE);
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(urlsOfTheLotsOfCamille()).isEqualTo(before);
  }

  @Test
  void listsTheLotsThatTheUserCreatedOrIsTheDonorOf() {
    Http.Response page = read(TestUsers.CAMILLE, MediaTypes.HAL_JSON_VALUE);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(page.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(page.header(HttpHeaders.ETAG)).matches(EntityTags.STRONG);
    assertThat(JsonPath.<String>read(page.body(), "$._links.self.href"))
        .isEqualTo(http.url(contract.path("lots", TestUsers.CAMILLE_ID)));
    String request = http.url(contract.path("lot", TestLots.DOMINIQUE_REQUEST_ID));
    assertThat(urlsOfTheLots(page))
        .containsSubsequence(request, http.url(contract.path("lot", TestLots.CAMILLE_OFFER_ID)))
        .doesNotContain(
            http.url(contract.path("lot", TestLots.TIE_LOWER_ID)),
            http.url(contract.path("lot", TestLots.TIE_HIGHER_ID)));
    String item = "$._embedded.item[?(@._links.self.href == '" + request + "')]";
    assertThat(JsonPath.<List<String>>read(page.body(), item + ".kind")).containsExactly("request");
    assertThat(JsonPath.<List<String>>read(page.body(), item + "._embedded.item[*].title"))
        .containsExactly("Jeu de société", "Lampe de bureau");
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"H-11", "H-12"})
  void returns404WhenTheReaderIsAnotherUser(String accept) {
    Http.Response refused = read(TestUsers.DOMINIQUE, accept);

    Refusals.assertRefused(refused, accept, 404, "Non trouvé");
    assertThat(refused.body()).doesNotContain("Jeu de société");
  }

  @Test
  void offersTheTemplateThatCreatesALot() {
    Http.Response page = read(TestUsers.CAMILLE, MediaTypes.HAL_FORMS_JSON_VALUE);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaTypes.HAL_FORMS_JSON)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(page.header(HttpHeaders.ETAG)).matches(EntityTags.STRONG);
    assertThat(JsonPath.<Map<String, Object>>read(page.body(), "$._templates"))
        .containsOnlyKeys("default");
    assertThat(JsonPath.<String>read(page.body(), "$._templates.default.method")).isEqualTo("POST");
    assertThat(JsonPath.<String>read(page.body(), "$._templates.default.contentType"))
        .isEqualTo(MediaType.APPLICATION_JSON_VALUE);
    assertThat(JsonPath.<List<String>>read(page.body(), "$._templates.default.properties[*].name"))
        .containsExactly("listings");
    assertThat(JsonPath.<Boolean>read(page.body(), "$._templates.default.properties[0].required"))
        .isTrue();
    assertThat(JsonPath.<String>read(page.body(), "$._templates.default.properties[0].prompt"))
        .isEqualTo("Identifiants des annonces");
  }

  /** The lots of camille, read by the user of the account. */
  private Http.Response read(TestUsers.Account account, String accept) {
    return http.get(
        contract.path("lots", TestUsers.CAMILLE_ID),
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.AUTHORIZATION,
        account.basic());
  }

  /** Posts to the lots of camille, and compares them before and after the refusal. */
  private Http.Response postThatCreatesNothing(
      TestUsers.Account account, String accept, String body) {
    List<String> before = urlsOfTheLotsOfCamille();
    Http.Response refused = post(account, TestUsers.CAMILLE_ID, accept, body);
    assertThat(urlsOfTheLotsOfCamille()).isEqualTo(before);
    return refused;
  }

  private List<String> urlsOfTheLotsOfCamille() {
    return urlsOfTheLots(read(TestUsers.CAMILLE, MediaTypes.HAL_JSON_VALUE));
  }

  private static List<String> urlsOfTheLots(Http.Response page) {
    return JsonPath.read(page.body(), "$._embedded.item[*]._links.self.href");
  }

  /** Publishes a listing of the donor and gives its URL. */
  private String publish(String title) {
    return published.publish(http, contract, donor.account(), TestLots.listingTitled(title));
  }

  private Http.Response create(TestUsers.Registered creator, String... listingUrls) {
    String[] ids = Arrays.stream(listingUrls).map(LotsApiTest::lastSegment).toArray(String[]::new);
    return post(creator.account(), creator.id(), MediaTypes.HAL_JSON_VALUE, listings(ids));
  }

  private static String lastSegment(String url) {
    return UriComponentsBuilder.fromUriString(url).build().getPathSegments().getLast();
  }

  private static String listings(String... listingIds) {
    return Arrays.stream(listingIds)
        .map(id -> "\"" + id + "\"")
        .collect(Collectors.joining(", ", "{\"listings\": [", "]}"));
  }

  private Http.Response post(TestUsers.Account account, String userId, String accept, String body) {
    return http.send(
        HttpMethod.POST,
        contract.path("lots", userId),
        body,
        HttpHeaders.CONTENT_TYPE,
        MediaType.APPLICATION_JSON_VALUE,
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.AUTHORIZATION,
        account.basic());
  }
}
