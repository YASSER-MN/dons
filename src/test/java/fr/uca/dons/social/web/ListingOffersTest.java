package fr.uca.dons.social.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.CreatedLots;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.PublishedListings;
import fr.uca.dons.support.TestLots;
import fr.uca.dons.support.TestUsers;
import fr.uca.dons.support.Urls;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

/** The links from a listing to the offers that hold it. */
class ListingOffersTest extends FunctionalTest {

  private static final String LINK_TEXT = "Voir un lot avec cette annonce";

  private final PublishedListings published = new PublishedListings();
  private final CreatedLots created = new CreatedLots();
  private TestUsers.Registered donor;
  private TestUsers.Registered taker;
  private String listing;

  @BeforeEach
  void publishAListing() {
    donor = TestUsers.register(http, contract, "offerdonor");
    taker = TestUsers.register(http, contract, "offertaker");
    listing =
        published.publish(http, contract, donor.account(), TestLots.listingTitled("Assiettes"));
  }

  @AfterEach
  void deleteTheLotsAndTheListing() {
    created.deleteAll(http);
    published.deleteAll(http, donor.account());
  }

  @Test
  void showsTheTenNewestOffersOnThePage() {
    List<String> offers = createOffers(11);

    Http.Response page = read(BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(page.body())
        .containsSubsequence(
            offers.reversed().subList(0, 10).stream()
                .map(offer -> "<p><a href=\"" + offer + "\">" + LINK_TEXT + "</a></p>")
                .toList())
        .doesNotContain(offers.getFirst());
  }

  @Test
  void linksTheTenNewestOffersInHal() {
    List<String> offers = createOffers(11);

    Http.Response answer = read(MediaTypes.HAL_JSON_VALUE);

    assertThat(answer.code()).isEqualTo(200);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(JsonPath.<List<String>>read(answer.body(), "$._links['dons:lot'][*].href"))
        .isEqualTo(offers.reversed().subList(0, 10));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        MediaTypes.HAL_JSON_VALUE,
        MediaTypes.HAL_FORMS_JSON_VALUE,
        MediaType.APPLICATION_JSON_VALUE
      })
  void linksASingleOfferAsAnArray(String accept) {
    String offer = createOffers(1).getFirst();

    Http.Response answer = read(accept);

    assertThat(answer.code()).isEqualTo(200);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.parseMediaType(accept)))
        .isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(JsonPath.<Object>read(answer.body(), "$._links['dons:lot']"))
        .isEqualTo(List.of(Map.of("href", offer)));
  }

  /** The donor can read the request, but it is no offer: no page of a listing links to it. */
  @ParameterizedTest
  @ValueSource(strings = {BROWSER_ACCEPT, MediaTypes.HAL_JSON_VALUE})
  void hidesARequestFromItsDonor(String accept) {
    String request = created.create(http, contract, taker, listing);

    Http.Response answer = read(accept, HttpHeaders.AUTHORIZATION, donor.account().basic());

    assertThat(answer.code()).isEqualTo(200);
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(answer.body()).doesNotContain(Urls.lastSegment(request), LINK_TEXT, "dons:lot\"");
  }

  @ParameterizedTest
  @ValueSource(strings = {BROWSER_ACCEPT, MediaTypes.HAL_JSON_VALUE})
  void hidesTheOffersFromAnAnonymousVisitor(String accept) {
    String offer = createOffers(1).getFirst();

    Http.Response answer = http.get(listing, HttpHeaders.ACCEPT, accept);

    assertThat(answer.code()).isEqualTo(200);
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("public, max-age=60, s-maxage=60");
    assertThat(answer.body()).doesNotContain(Urls.lastSegment(offer), LINK_TEXT, "dons:lot\"");
  }

  @ParameterizedTest
  @ValueSource(strings = {BROWSER_ACCEPT, MediaTypes.HAL_JSON_VALUE})
  void returns200WithAnotherTagWhenAnOfferWasAdded(String accept) {
    String before = read(accept).header(HttpHeaders.ETAG);
    String offer = createOffers(1).getFirst();

    Http.Response after =
        read(
            accept,
            HttpHeaders.IF_NONE_MATCH,
            before,
            HttpHeaders.AUTHORIZATION,
            taker.account().basic());

    assertThat(after.code()).isEqualTo(200);
    assertThat(after.headerValues(HttpHeaders.ETAG)).hasSize(1).doesNotContain(before);
    assertThat(after.body()).contains(offer);
  }

  /** The offer changes the tag of the donor too, but not the version that the edit relies on. */
  @Test
  void returns200WhenAnOfferWasAddedAfterTheReadOfAnEdit() {
    String read =
        read(MediaTypes.HAL_JSON_VALUE, HttpHeaders.AUTHORIZATION, donor.account().basic())
            .header(HttpHeaders.ETAG);
    createOffers(1);

    Http.Response edited =
        http.send(
            HttpMethod.PATCH,
            listing,
            "{\"title\": \"Assiettes creuses\"}",
            HttpHeaders.CONTENT_TYPE,
            "application/merge-patch+json",
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.IF_MATCH,
            read,
            HttpHeaders.AUTHORIZATION,
            donor.account().basic());

    assertThat(edited.code()).isEqualTo(200);
    assertThat(edited.headerValues(HttpHeaders.ETAG)).hasSize(1).doesNotContain(read);
    assertThat(JsonPath.<String>read(edited.body(), "$.title")).isEqualTo("Assiettes creuses");
  }

  /** Lots of the donor that hold the listing, the oldest first. */
  private List<String> createOffers(int count) {
    return IntStream.range(0, count)
        .mapToObj(position -> created.create(http, contract, donor, listing))
        .toList();
  }

  private Http.Response read(String accept) {
    return read(accept, HttpHeaders.AUTHORIZATION, taker.account().basic());
  }

  private Http.Response read(String accept, String... headers) {
    String[] all = new String[headers.length + 2];
    all[0] = HttpHeaders.ACCEPT;
    all[1] = accept;
    System.arraycopy(headers, 0, all, 2, headers.length);
    return http.get(listing, all);
  }
}
