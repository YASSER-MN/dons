package fr.uca.dons.social.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.Alternates;
import fr.uca.dons.support.CreatedLots;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.PublishedListings;
import fr.uca.dons.support.Refusals;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestLots;
import fr.uca.dons.support.TestUsers;
import fr.uca.dons.support.Urls;
import java.util.List;
import java.util.Map;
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

/** Each test has its own donor, who offers a lot of one listing, the plates. */
class LotItemApiTest extends FunctionalTest {

  private final PublishedListings published = new PublishedListings();
  private final CreatedLots created = new CreatedLots();
  private TestUsers.Registered donor;
  private String plates;
  private String lot;

  @BeforeEach
  void createAnOffer() {
    donor = TestUsers.register(http, contract, "itemdonor");
    plates = publish("Assiettes");
    lot = created.create(http, contract, donor, plates);
  }

  @AfterEach
  void deleteTheOfferAndItsListings() {
    created.deleteAll(http);
    published.deleteAll(http, donor.account());
  }

  @Test
  @Req("F-11")
  void returns201AndAddsTheListing() {
    String glasses = publish("Verres");
    Http.Response before = read(lot);

    Http.Response answer = put(itemOf(glasses));

    assertThat(answer.code()).isEqualTo(201);
    assertThat(answer.header(HttpHeaders.LOCATION)).isEqualTo(http.url(itemOf(glasses)));
    assertThat(answer.headerValues(HttpHeaders.CONTENT_LOCATION)).isEmpty();
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(answer.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(answer.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(JsonPath.<String>read(answer.body(), "$.title")).isEqualTo("Verres");
    assertThat(JsonPath.<Boolean>read(answer.body(), "$.given")).isFalse();
    assertThat(JsonPath.<String>read(answer.body(), "$._links.self.href"))
        .isEqualTo(http.url(itemOf(glasses)));
    assertThat(JsonPath.<String>read(answer.body(), "$._links.collection.href")).isEqualTo(lot);
    assertThat(JsonPath.<String>read(answer.body(), "$._links.related.href")).isEqualTo(glasses);
    Http.Response after = read(lot);
    assertThat(itemsOf(after)).containsExactly(http.url(itemOf(plates)), http.url(itemOf(glasses)));
    assertThat(after.header(HttpHeaders.ETAG)).isNotEqualTo(before.header(HttpHeaders.ETAG));
  }

  @Test
  void returns200WithNoChangeWhenTheListingIsAnItem() {
    Http.Response before = read(lot);

    Http.Response answer = put(itemOf(plates));

    assertThat(answer.code()).isEqualTo(200);
    assertThat(answer.header(HttpHeaders.CONTENT_LOCATION)).isEqualTo(http.url(itemOf(plates)));
    assertThat(answer.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(JsonPath.<String>read(answer.body(), "$.title")).isEqualTo("Assiettes");
    assertThat(read(lot).header(HttpHeaders.ETAG)).isEqualTo(before.header(HttpHeaders.ETAG));
  }

  /** The PUT asks for a state that the lot already has, so nothing is added. */
  @Test
  void returns200WhenTheItemIsNowGiven() {
    published.give(http, donor.account(), plates);

    Http.Response answer = put(itemOf(plates));

    assertThat(answer.code()).isEqualTo(200);
    assertThat(answer.header(HttpHeaders.CONTENT_LOCATION)).isEqualTo(http.url(itemOf(plates)));
    assertThat(JsonPath.<Boolean>read(answer.body(), "$.given")).isTrue();
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("F-11")
  void returns409WithAProblemTypeWhenTheListingHasAnotherDonor(String accept) {
    String ofAnotherDonor = itemOf(contract.path("listing", TestListings.MARKUP_ID));

    Http.Response refused = putThatChangesNothing(ofAnotherDonor, accept);

    Refusals.assertConflictOfType(
        refused,
        accept,
        http.url(contract.path("problem", "other-donor")),
        "Annonce d'un autre donateur");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  void returns409WithAProblemTypeWhenTheListingIsGiven(String accept) {
    String glasses = publish("Verres");
    published.give(http, donor.account(), glasses);

    Http.Response refused = putThatChangesNothing(itemOf(glasses), accept);

    Refusals.assertConflictOfType(
        refused, accept, http.url(contract.path("problem", "given-listing")), "Annonce donnée");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
  }

  static Stream<Arguments> missingListingsInBothFormats() {
    return Stream.of(TestListings.NO_SUCH_ID, TestListings.DELETED_ID)
        .flatMap(listingId ->
            Stream.of(MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT)
                .map(accept -> arguments(listingId, accept)));
  }

  @ParameterizedTest
  @MethodSource("missingListingsInBothFormats")
  @Req("H-11")
  void returns404WhenNoListingHasTheId(String listingId, String accept) {
    Http.Response refused =
        putThatChangesNothing(itemOf(contract.path("listing", listingId)), accept);

    Refusals.assertRefused(refused, accept, 404, "Non trouvé");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
  }

  /** The item is a member of a set: the write of another client cannot be lost. */
  @Test
  @Req("H-09")
  void addsAnItemWithNoPrecondition() {
    String glasses = publish("Verres");

    Http.Response answer = put(itemOf(glasses));

    assertThat(answer.code()).isEqualTo(201);
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(itemsOf(read(lot)))
        .containsExactly(http.url(itemOf(plates)), http.url(itemOf(glasses)));
  }

  @Test
  @Req("H-09")
  void removesAnItemWithNoPrecondition() {
    Http.Response answer = send(HttpMethod.DELETE, itemOf(plates), MediaTypes.HAL_JSON_VALUE);

    assertThat(answer.code()).isEqualTo(204);
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(itemsOf(read(lot))).isEmpty();
  }

  @Test
  void returns201WithTheDeleteTemplateWhenTheClientAcceptsOnlyHalForms() {
    String glasses = publish("Verres");

    Http.Response answer = send(HttpMethod.PUT, itemOf(glasses), MediaTypes.HAL_FORMS_JSON_VALUE);

    assertThat(answer.code()).isEqualTo(201);
    assertThat(answer.header(HttpHeaders.LOCATION)).isEqualTo(http.url(itemOf(glasses)));
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaTypes.HAL_FORMS_JSON)).isTrue();
    assertThat(JsonPath.<List<String>>read(answer.body(), "$._templates.*.method"))
        .containsExactly("DELETE");
  }

  /** The PUT reads no body, and refuses one of a type that its contract row does not name. */
  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("H-06")
  void returns415AndAddsNothingWhenTheBodyIsPlainText(String accept) {
    String glasses = publish("Verres");
    String tagBefore = read(lot).header(HttpHeaders.ETAG);

    Http.Response refused =
        http.send(
            HttpMethod.PUT,
            itemOf(glasses),
            "verres",
            HttpHeaders.CONTENT_TYPE,
            MediaType.TEXT_PLAIN_VALUE,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.AUTHORIZATION,
            donor.account().basic());

    Refusals.assertRefused(refused, accept, 415, "Type de média non pris en charge");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(read(lot).header(HttpHeaders.ETAG)).isEqualTo(tagBefore);
  }

  @Test
  @Req("H-05")
  void returns406AndAddsNothingWhenAcceptIsHtml() {
    String glasses = publish("Verres");

    Http.Response refused = putThatChangesNothing(itemOf(glasses), MediaType.TEXT_HTML_VALUE);

    Refusals.assertRefused(refused, BROWSER_ACCEPT, 406, "Non acceptable");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    Alternates.assertTheAlternates(
        http.url(itemOf(glasses)),
        refused.headerValues(HttpHeaders.LINK),
        List.of(
            MediaTypes.HAL_FORMS_JSON_VALUE,
            MediaTypes.HAL_JSON_VALUE,
            MediaType.APPLICATION_JSON_VALUE));
  }

  /** An offer is read by each user. Only its creator removes an item: no HAL-FORMS for others. */
  @Test
  void showsAnItemToAReaderOfTheLot() {
    Http.Response item = readAsCamille(itemOf(plates), MediaTypes.HAL_JSON_VALUE);

    assertThat(item.code()).isEqualTo(200);
    assertThat(item.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(item.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(item.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(item.headerValues(HttpHeaders.ETAG)).isEmpty();
    Alternates.assertTheAlternates(
        http.url(itemOf(plates)),
        item.headerValues(HttpHeaders.LINK),
        List.of(MediaType.APPLICATION_JSON_VALUE));
    assertThat(JsonPath.<String>read(item.body(), "$.title")).isEqualTo("Assiettes");
    assertThat(JsonPath.<Map<String, Object>>read(item.body(), "$._links"))
        .containsOnlyKeys("self", "collection", "related");
  }

  @Test
  void offersTheRemovalOfAnItemToTheCreatorOnly() {
    Http.Response own = send(HttpMethod.GET, itemOf(plates), MediaTypes.HAL_FORMS_JSON_VALUE);
    Http.Response ofAnother = readAsCamille(itemOf(plates), MediaTypes.HAL_FORMS_JSON_VALUE);

    assertThat(own.code()).isEqualTo(200);
    assertThat(own.contentType().equalsTypeAndSubtype(MediaTypes.HAL_FORMS_JSON)).isTrue();
    assertThat(JsonPath.<List<String>>read(own.body(), "$._templates.*.method"))
        .containsExactly("DELETE");
    Refusals.assertRefused(ofAnother, MediaType.APPLICATION_JSON_VALUE, 406, "Non acceptable");
  }

  static Stream<Arguments> listingsThatAreNoItems() {
    return Stream.of(MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT)
        .flatMap(accept ->
            Stream.of(
                arguments(TestLots.CAMILLE_OFFER_ID, TestListings.MARKUP_ID, accept),
                arguments(TestLots.CAMILLE_OFFER_ID, TestListings.NO_SUCH_ID, accept),
                arguments(TestLots.DOMINIQUE_REQUEST_ID, TestListings.DELETED_ID, accept)));
  }

  /** A deleted listing leaves the lots that hold it. */
  @ParameterizedTest
  @MethodSource("listingsThatAreNoItems")
  @Req("H-11")
  void returns404WhenTheListingIsNoItemOfTheLot(String lotId, String listingId, String accept) {
    Http.Response refused = readAsCamille(contract.path("lot-item", lotId, listingId), accept);

    Refusals.assertRefused(refused, accept, 404, "Non trouvé");
  }

  @Test
  void returns204EachTimeWhenTheItemIsRemoved() {
    Http.Response first = send(HttpMethod.DELETE, itemOf(plates), MediaTypes.HAL_JSON_VALUE);
    String tagWithoutTheItem = read(lot).header(HttpHeaders.ETAG);
    Http.Response second = send(HttpMethod.DELETE, itemOf(plates), MediaTypes.HAL_JSON_VALUE);

    for (Http.Response removed : List.of(first, second)) {
      assertThat(removed.code()).isEqualTo(204);
      assertThat(removed.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
      assertThat(removed.body()).isEmpty();
    }
    assertThat(read(itemOf(plates)).code()).isEqualTo(404);
    assertThat(read(lot).header(HttpHeaders.ETAG)).isEqualTo(tagWithoutTheItem);
  }

  @Test
  @Req("F-11")
  void keepsTheDonorWhenTheLotIsEmpty() {
    send(HttpMethod.DELETE, itemOf(plates), MediaTypes.HAL_JSON_VALUE);

    Http.Response refused =
        putThatChangesNothing(
            itemOf(contract.path("listing", TestListings.MARKUP_ID)),
            MediaType.APPLICATION_JSON_VALUE);

    Http.Response empty = read(lot);
    assertThat(empty.code()).isEqualTo(200);
    assertThat(itemsOf(empty)).isEmpty();
    Refusals.assertConflictOfType(
        refused,
        MediaType.APPLICATION_JSON_VALUE,
        http.url(contract.path("problem", "other-donor")),
        "Annonce d'un autre donateur");
  }

  private String publish(String title) {
    return published.publish(http, contract, donor.account(), TestLots.listingTitled(title));
  }

  /** A PUT of the donor, with the tag of the lot compared before and after it. */
  private Http.Response putThatChangesNothing(String path, String accept) {
    String tagBefore = read(lot).header(HttpHeaders.ETAG);
    Http.Response refused = send(HttpMethod.PUT, path, accept);
    assertThat(read(lot).header(HttpHeaders.ETAG)).isEqualTo(tagBefore);
    return refused;
  }

  private Http.Response readAsCamille(String path, String accept) {
    return http.get(
        path, HttpHeaders.ACCEPT, accept, HttpHeaders.AUTHORIZATION, TestUsers.CAMILLE.basic());
  }

  /** The path of the listing as an item of the lot of the test. */
  private String itemOf(String listingUrl) {
    return contract.path("lot-item", Urls.lastSegment(lot), Urls.lastSegment(listingUrl));
  }

  private static List<String> itemsOf(Http.Response lot) {
    return JsonPath.read(lot.body(), "$._embedded.item[*]._links.self.href");
  }

  private Http.Response read(String path) {
    return send(HttpMethod.GET, path, MediaTypes.HAL_JSON_VALUE);
  }

  private Http.Response put(String path) {
    return send(HttpMethod.PUT, path, MediaTypes.HAL_JSON_VALUE);
  }

  /** A request of the donor with no body and no precondition. */
  private Http.Response send(HttpMethod method, String path, String accept) {
    return http.send(
        method,
        path,
        null,
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.AUTHORIZATION,
        donor.account().basic());
  }
}
