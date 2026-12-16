package fr.uca.dons.social.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import fr.uca.dons.support.CreatedLots;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.PublishedListings;
import fr.uca.dons.support.Refusals;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestLots;
import fr.uca.dons.support.TestUsers;
import fr.uca.dons.support.Urls;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

/** Each test has its own donor, who offers a lot of one listing, the plates. */
class LotDeleteTest extends FunctionalTest {

  private final PublishedListings published = new PublishedListings();
  private final CreatedLots created = new CreatedLots();
  private TestUsers.Registered donor;
  private String plates;
  private String lot;

  @BeforeEach
  void createAnOffer() {
    donor = TestUsers.register(http, contract, "deletedonor");
    plates =
        published.publish(http, contract, donor.account(), TestLots.listingTitled("Assiettes"));
    lot = created.create(http, contract, donor, plates);
  }

  @AfterEach
  void deleteTheOfferAndItsListing() {
    created.deleteAll(http);
    published.deleteAll(http, donor.account());
  }

  @Test
  void returns204AndKeepsTheListings() {
    String tag = read(lot).header(HttpHeaders.ETAG);

    Http.Response deleted = delete(MediaType.APPLICATION_JSON_VALUE, HttpHeaders.IF_MATCH, tag);

    assertThat(deleted.code()).isEqualTo(204);
    created.forget(lot);
    assertThat(deleted.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(deleted.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(deleted.body()).isEmpty();
    assertThat(read(lot).code()).isEqualTo(404);
    assertThat(read(plates).code()).isEqualTo(200);
  }

  static Stream<Arguments> headersWithNoPreconditionInBothFormats() {
    return Stream.of(
            List.<String>of(),
            List.of(HttpHeaders.IF_UNMODIFIED_SINCE, "Fri, 01 Jan 2100 00:00:00 GMT"))
        .flatMap(headers ->
            Stream.of(MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT)
                .map(accept -> arguments(headers, accept)));
  }

  /**
   * RFC 9110, section 13.1.4: a lot has no modification date, so If-Unmodified-Since is ignored,
   * here a date after any creation.
   */
  @ParameterizedTest
  @MethodSource("headersWithNoPreconditionInBothFormats")
  @Req("H-09")
  void returns428WhenIfMatchIsMissing(List<String> headers, String accept) {
    String tagBefore = read(lot).header(HttpHeaders.ETAG);

    Http.Response refused = delete(accept, headers.toArray(String[]::new));

    Refusals.assertRefused(refused, accept, 428, "Précondition requise");
    assertThat(read(lot).header(HttpHeaders.ETAG)).isEqualTo(tagBefore);
  }

  /** The lot lost an item after this tag was read. */
  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("H-09")
  void returns412WhenIfMatchIsStale(String accept) {
    String stale = read(lot).header(HttpHeaders.ETAG);
    Http.Response removed =
        http.send(
            HttpMethod.DELETE,
            contract.path("lot-item", Urls.lastSegment(lot), Urls.lastSegment(plates)),
            null,
            HttpHeaders.AUTHORIZATION,
            donor.account().basic());
    assertThat(removed.code()).isEqualTo(204);

    Http.Response refused = delete(accept, HttpHeaders.IF_MATCH, stale);

    Refusals.assertRefused(refused, accept, 412, "Précondition échouée");
    assertThat(read(lot).code()).isEqualTo(200);
  }

  private Http.Response read(String url) {
    return http.get(
        url,
        HttpHeaders.ACCEPT,
        MediaType.APPLICATION_JSON_VALUE,
        HttpHeaders.AUTHORIZATION,
        donor.account().basic());
  }

  private Http.Response delete(String accept, String... preconditions) {
    Stream<String> headers =
        Stream.concat(
            Stream.of(
                HttpHeaders.ACCEPT, accept, HttpHeaders.AUTHORIZATION, donor.account().basic()),
            Stream.of(preconditions));
    return http.send(HttpMethod.DELETE, lot, null, headers.toArray(String[]::new));
  }
}
