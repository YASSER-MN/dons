package fr.uca.dons.messaging.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.messaging.application.ConcurrentCreation;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.PublishedListings;
import fr.uca.dons.support.Refusals;
import fr.uca.dons.support.TestConversations;
import fr.uca.dons.support.TestLots;
import fr.uca.dons.support.TestUsers;
import fr.uca.dons.support.Urls;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

/** Another request commits the same conversation after the check of this one, before its insert. */
@Import(ConcurrentCreation.class)
class ConversationRaceTest extends FunctionalTest {

  private final PublishedListings published = new PublishedListings();
  private final ConcurrentCreation concurrent;
  private TestUsers.Registered donor;
  private TestUsers.Registered reader;

  ConversationRaceTest(@Autowired ConcurrentCreation concurrent) {
    this.concurrent = concurrent;
  }

  @BeforeEach
  void registerTheDonorAndAReader() {
    donor = TestUsers.register(http, contract, "racedonor");
    reader = TestUsers.register(http, contract, "racereader");
  }

  @AfterEach
  void deleteTheListings() {
    published.deleteAll(http, donor.account());
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  void returns409WithTheLinkWhenAnotherRequestCommitsFirst(String accept) {
    String vase =
        published.publish(http, contract, donor.account(), TestLots.listingTitled("Vase"));

    Http.Response refused =
        http.send(
            HttpMethod.POST,
            contract.path("conversations"),
            TestConversations.bodyAboutListing(Urls.lastSegment(vase), "Est-il disponible ?"),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.AUTHORIZATION,
            reader.account().basic());

    Refusals.assertConflictOfType(
        refused,
        accept,
        http.url(contract.path("problem", "conversation-exists")),
        "Conversation existante");
    String committed = http.url(contract.path("conversation", concurrent.committedId().toString()));
    assertThat(refused.headerValues(HttpHeaders.LINK))
        .containsExactly("<" + committed + ">;rel=\"related\"");
  }
}
