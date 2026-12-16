package fr.uca.dons.messaging.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.AllowHeader;
import fr.uca.dons.support.Alternates;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.PublishedListings;
import fr.uca.dons.support.Refusals;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestConversations;
import fr.uca.dons.support.TestLots;
import fr.uca.dons.support.TestUsers;
import fr.uca.dons.support.Urls;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

class ConversationWriteRefusalTest extends FunctionalTest {

  private final PublishedListings published = new PublishedListings();
  private TestUsers.Registered donor;
  private TestUsers.Registered reader;
  private String listingId;

  @BeforeEach
  void publishAListing() {
    donor = TestUsers.register(http, contract, "askeddonor");
    reader = TestUsers.register(http, contract, "askingreader");
    listingId =
        Urls.lastSegment(
            published.publish(http, contract, donor.account(), TestLots.listingTitled("Chaises")));
  }

  @AfterEach
  void deleteTheListing() {
    published.deleteAll(http, donor.account());
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("H-12")
  void returns401WhenCredentialsAreMissing(String accept) {
    Http.Response refused =
        http.send(
            HttpMethod.POST,
            contract.path("conversations"),
            body(),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            accept);

    Refusals.assertChallenged(refused, accept);
    assertThatNothingWasCreated(refused);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  void returns400WhenTheListingIsNoId(String accept) {
    String body = TestConversations.bodyAboutListing("chaises", "Bonjour");

    Http.Response refused = post(body, MediaType.APPLICATION_JSON_VALUE, accept);

    Refusals.assertRefused(refused, accept, 400, "Requête incorrecte");
    assertThatNothingWasCreated(refused);
  }

  @Test
  @Req("H-05")
  void returns406AndCreatesNothingWhenAcceptIsRefused() {
    Http.Response refused =
        post(body(), MediaType.APPLICATION_JSON_VALUE, MediaType.TEXT_HTML_VALUE);

    Refusals.assertRefused(refused, BROWSER_ACCEPT, 406, "Non acceptable");
    Alternates.assertTheAlternates(
        http.url(contract.path("conversations")),
        refused.headerValues(HttpHeaders.LINK),
        List.of(MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE));
    assertThatNothingWasCreated(refused);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("H-06")
  void returns415AndCreatesNothingWhenMediaTypeIsWrong(String accept) {
    String body = "<conversation><listing>" + listingId + "</listing></conversation>";

    Http.Response refused = post(body, MediaType.APPLICATION_XML_VALUE, accept);

    Refusals.assertRefused(refused, accept, 415, "Type de média non pris en charge");
    assertThat(refused.headerValues(HttpHeaders.ACCEPT))
        .containsExactly(MediaType.APPLICATION_JSON_VALUE);
    assertThatNothingWasCreated(refused);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("H-04")
  void returns405WhenTheConversationsAreRead(String accept) {
    Http.Response refused = http.get(contract.path("conversations"), HttpHeaders.ACCEPT, accept);

    Refusals.assertRefused(refused, accept, 405, "Méthode non autorisée");
    assertThat(AllowHeader.of(refused)).containsExactly("OPTIONS", "POST");
  }

  /** The reader has one conversation about a listing at most, so a stored one would give 409. */
  private void assertThatNothingWasCreated(Http.Response refused) {
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    Http.Response accepted =
        post(body(), MediaType.APPLICATION_JSON_VALUE, MediaTypes.HAL_JSON_VALUE);
    assertThat(accepted.code()).isEqualTo(201);
  }

  private String body() {
    return TestConversations.bodyAboutListing(listingId, "Bonjour");
  }

  private Http.Response post(String body, String contentType, String accept) {
    return http.send(
        HttpMethod.POST,
        contract.path("conversations"),
        body,
        HttpHeaders.CONTENT_TYPE,
        contentType,
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.AUTHORIZATION,
        reader.account().basic());
  }
}
