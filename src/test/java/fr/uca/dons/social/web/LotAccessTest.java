package fr.uca.dons.social.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Refusals;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestLots;
import fr.uca.dons.support.TestUsers;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

class LotAccessTest extends FunctionalTest {

  /** The lots of the reader do not hold this one, so the answer has no link to them. */
  @Test
  void showsAnOfferToAnotherUser() {
    Http.Response offer =
        read(TestLots.CAMILLE_OFFER_ID, TestUsers.DOMINIQUE, MediaTypes.HAL_JSON_VALUE);

    assertThat(offer.code()).isEqualTo(200);
    assertThat(offer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(JsonPath.<String>read(offer.body(), "$.kind")).isEqualTo("offer");
    assertThat(JsonPath.<Map<String, Object>>read(offer.body(), "$._links"))
        .containsOnlyKeys("self", "author", "dons:donor", "curies");
  }

  @Test
  void showsARequestToTheDonor() {
    Http.Response request =
        read(TestLots.DOMINIQUE_REQUEST_ID, TestUsers.CAMILLE, MediaTypes.HAL_JSON_VALUE);

    assertThat(request.code()).isEqualTo(200);
    assertThat(request.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("private, no-cache");
    assertThat(JsonPath.<String>read(request.body(), "$.kind")).isEqualTo("request");
    assertThat(JsonPath.<String>read(request.body(), "$._links.collection.href"))
        .isEqualTo(http.url(contract.path("lots", TestUsers.CAMILLE_ID)));
  }

  /** The author of a resource is who created it (IANA registry of link relations, RFC 8288). */
  @Test
  void linksARequestToItsCreatorAndToItsDonor() {
    Http.Response request =
        read(TestLots.DOMINIQUE_REQUEST_ID, TestUsers.CAMILLE, MediaTypes.HAL_JSON_VALUE);

    assertThat(request.code()).isEqualTo(200);
    assertThat(request.headerValues(HttpHeaders.CONTENT_TYPE))
        .containsExactly(MediaTypes.HAL_JSON_VALUE);
    assertThat(JsonPath.<String>read(request.body(), "$._links.author.href"))
        .isEqualTo(http.url(contract.path("user", TestUsers.DOMINIQUE_ID)));
    assertThat(JsonPath.<String>read(request.body(), "$._links['dons:donor'].href"))
        .isEqualTo(http.url(contract.path("user", TestUsers.CAMILLE_ID)));
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"H-11", "H-12"})
  void returns404ForARequestThatAThirdUserReadsAsForAnUnknownLot(String accept) {
    TestUsers.Account stranger = TestUsers.register(http, contract, "stranger").account();

    Http.Response hidden = read(TestLots.DOMINIQUE_REQUEST_ID, stranger, accept);
    Http.Response unknown = read(TestUsers.CAMILLE_ID, stranger, accept);

    Refusals.assertRefused(hidden, accept, 404, "Non trouvé");
    Refusals.assertRefused(unknown, accept, 404, "Non trouvé");
    assertThat(hidden.body().replace(TestLots.DOMINIQUE_REQUEST_ID, TestUsers.CAMILLE_ID))
        .isEqualTo(unknown.body());
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"H-11", "H-12"})
  void returns404WhenAThirdUserReadsAnItemOfARequest(String accept) {
    TestUsers.Account stranger = TestUsers.register(http, contract, "stranger").account();

    Http.Response refused =
        http.get(
            itemOfTheRequest(),
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.AUTHORIZATION,
            stranger.basic());

    Refusals.assertRefused(refused, accept, 404, "Non trouvé");
    assertThat(refused.body()).doesNotContain("Jeu de société");
  }

  static Stream<Arguments> itemWritesInBothFormats() {
    return Stream.of(HttpMethod.PUT, HttpMethod.DELETE)
        .flatMap(method ->
            Stream.of(MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT)
                .map(accept -> arguments(method, accept)));
  }

  /** The donor of a request reads it, and only its creator changes it. */
  @ParameterizedTest
  @MethodSource("itemWritesInBothFormats")
  @Req("H-12")
  void returns403WhenTheDonorOfARequestWritesAnItem(HttpMethod method, String accept) {
    String tagBefore = tagOfTheRequest();

    Http.Response refused = write(method, itemOfTheRequest(), TestUsers.CAMILLE, accept);

    Refusals.assertRefused(refused, accept, 403, "Interdit");
    assertThat(tagOfTheRequest()).isEqualTo(tagBefore);
  }

  @ParameterizedTest
  @MethodSource("itemWritesInBothFormats")
  @Req({"H-11", "H-12"})
  void returns404WhenAThirdUserWritesAnItemOfARequest(HttpMethod method, String accept) {
    TestUsers.Account stranger = TestUsers.register(http, contract, "stranger").account();
    String tagBefore = tagOfTheRequest();

    Http.Response refused = write(method, itemOfTheRequest(), stranger, accept);

    Refusals.assertRefused(refused, accept, 404, "Non trouvé");
    assertThat(tagOfTheRequest()).isEqualTo(tagBefore);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("H-12")
  void returns403WhenTheDonorOfARequestDeletesIt(String accept) {
    String tag = tagOfTheRequest();

    Http.Response refused =
        write(
            HttpMethod.DELETE,
            contract.path("lot", TestLots.DOMINIQUE_REQUEST_ID),
            TestUsers.CAMILLE,
            accept,
            HttpHeaders.IF_MATCH,
            tag);

    Refusals.assertRefused(refused, accept, 403, "Interdit");
    assertThat(tagOfTheRequest()).isEqualTo(tag);
  }

  /** Every user reads an offer, and only its creator changes it. */
  @ParameterizedTest
  @MethodSource("itemWritesInBothFormats")
  @Req("H-12")
  void returns403WhenAnotherUserWritesAnItemOfAnOffer(HttpMethod method, String accept) {
    String item = contract.path("lot-item", TestLots.CAMILLE_OFFER_ID, TestListings.OLD_NEWEST_ID);
    String tagBefore = tagOfTheOffer();

    Http.Response refused = write(method, item, TestUsers.DOMINIQUE, accept);

    Refusals.assertRefused(refused, accept, 403, "Interdit");
    assertThat(tagOfTheOffer()).isEqualTo(tagBefore);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("H-12")
  void returns403WhenAnotherUserDeletesAnOffer(String accept) {
    String tag = tagOfTheOffer();

    Http.Response refused =
        write(
            HttpMethod.DELETE,
            contract.path("lot", TestLots.CAMILLE_OFFER_ID),
            TestUsers.DOMINIQUE,
            accept,
            HttpHeaders.IF_MATCH,
            tag);

    Refusals.assertRefused(refused, accept, 403, "Interdit");
    assertThat(tagOfTheOffer()).isEqualTo(tag);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"H-11", "H-12"})
  void returns404WhenAThirdUserDeletesARequest(String accept) {
    TestUsers.Account stranger = TestUsers.register(http, contract, "stranger").account();
    String tag = tagOfTheRequest();

    Http.Response refused =
        write(
            HttpMethod.DELETE,
            contract.path("lot", TestLots.DOMINIQUE_REQUEST_ID),
            stranger,
            accept,
            HttpHeaders.IF_MATCH,
            tag);

    Refusals.assertRefused(refused, accept, 404, "Non trouvé");
    assertThat(tagOfTheRequest()).isEqualTo(tag);
  }

  private String itemOfTheRequest() {
    return contract.path("lot-item", TestLots.DOMINIQUE_REQUEST_ID, TestListings.OLD_NEWEST_ID);
  }

  private String tagOfTheRequest() {
    return tagOf(TestLots.DOMINIQUE_REQUEST_ID, TestUsers.DOMINIQUE);
  }

  private String tagOfTheOffer() {
    return tagOf(TestLots.CAMILLE_OFFER_ID, TestUsers.CAMILLE);
  }

  private String tagOf(String lotId, TestUsers.Account creator) {
    Http.Response lot = read(lotId, creator, MediaTypes.HAL_JSON_VALUE);
    assertThat(lot.code()).isEqualTo(200);
    return lot.header(HttpHeaders.ETAG);
  }

  private Http.Response write(
      HttpMethod method,
      String path,
      TestUsers.Account writer,
      String accept,
      String... preconditions) {
    Stream<String> headers =
        Stream.concat(
            Stream.of(HttpHeaders.ACCEPT, accept, HttpHeaders.AUTHORIZATION, writer.basic()),
            Stream.of(preconditions));
    return http.send(method, path, null, headers.toArray(String[]::new));
  }

  private Http.Response read(String lotId, TestUsers.Account reader, String accept) {
    return http.get(
        contract.path("lot", lotId),
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.AUTHORIZATION,
        reader.basic());
  }
}
