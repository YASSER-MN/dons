package fr.uca.dons.messaging.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.AllowHeader;
import fr.uca.dons.support.Browser;
import fr.uca.dons.support.CreatedLots;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.MessagingRequests;
import fr.uca.dons.support.PublishedListings;
import fr.uca.dons.support.Refusals;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestConversations;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestLots;
import fr.uca.dons.support.TestUsers;
import fr.uca.dons.support.Urls;
import java.io.IOException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponentsBuilder;

class ConversationCreateFormRefusalTest extends FunctionalTest {

  private static final String GET = "GET";
  private static final String POST = "POST";

  private final PublishedListings published = new PublishedListings();
  private final CreatedLots lots = new CreatedLots();
  private TestUsers.Registered donor;
  private TestUsers.Registered reader;

  @BeforeEach
  void registerTheDonorAndAReader() {
    donor = TestUsers.register(http, contract, "refusedonor");
    reader = TestUsers.register(http, contract, "refusereader");
  }

  @AfterEach
  void deleteTheLotsAndTheListings() {
    lots.deleteAll(http);
    published.deleteAll(http, donor.account());
  }

  @ParameterizedTest
  @ValueSource(strings = {GET, POST})
  void returns400WhenBothSubjectsAreNamed(String method) {
    String form =
        UriComponentsBuilder.fromUriString(contract.path("conversation-create-form"))
            .queryParam("listing", TestListings.MARKUP_ID)
            .queryParam("lot", TestLots.TIE_LOWER_ID)
            .build()
            .toUriString();

    assertThatItIsRefused(request(method, form, reader), 400, "Requête incorrecte", reader);
  }

  @ParameterizedTest
  @CsvSource({"GET,listing", "GET,lot", "POST,listing", "POST,lot"})
  void returns400WhenTheSubjectIsNoId(String method, String parameter) {
    String form = MessagingRequests.formAbout(contract, parameter, "verre");

    assertThatItIsRefused(request(method, form, reader), 400, "Requête incorrecte", reader);
  }

  @Test
  void returns400WhenNoSubjectIsNamedInTheSubmittedForm() {
    Http.Response refused = request(POST, contract.path("conversation-create-form"), reader);

    assertThatItIsRefused(refused, 400, "Requête incorrecte", reader);
  }

  @ParameterizedTest
  @CsvSource({"GET,listing", "GET,lot", "POST,listing", "POST,lot"})
  @Req("H-11")
  void returns404WhenTheSubjectIsUnknown(String method, String parameter) {
    String form = MessagingRequests.formAbout(contract, parameter, TestListings.NO_SUCH_ID);

    assertThatItIsRefused(request(method, form, reader), 404, "Non trouvé", reader);
  }

  @ParameterizedTest
  @ValueSource(strings = {GET, POST})
  @Req({"S-05", "H-11", "H-12"})
  void returns404WhenTheLotIsARequestOfOthers(String method) {
    String form = MessagingRequests.formAbout(contract, "lot", TestLots.DOMINIQUE_REQUEST_ID);

    assertThatItIsRefused(request(method, form, reader), 404, "Non trouvé", reader);
  }

  /**
   * Only the validation refuses a blank text: a 404 shows that the check of the reader hides it.
   */
  @Test
  @Req({"S-05", "H-11", "H-12"})
  void returns404WhenABlankTextIsSentAboutARequestOfOthers() {
    String form = MessagingRequests.formAbout(contract, "lot", TestLots.DOMINIQUE_REQUEST_ID);

    Http.Response refused = submit(form, reader, BROWSER_ACCEPT, " ");

    assertThatItIsRefused(refused, 404, "Non trouvé", reader);
  }

  @ParameterizedTest
  @ValueSource(strings = {GET, POST})
  @Req("H-11")
  void returns410WhenTheListingIsDeleted(String method) {
    String form = MessagingRequests.formAbout(contract, "listing", TestListings.DELETED_ID);

    assertThatItIsRefused(request(method, form, reader), 410, "Ressource supprimée", reader);
  }

  @ParameterizedTest
  @ValueSource(strings = {GET, POST})
  @Req({"S-05", "H-12"})
  void returns403WhenTheListingIsTheirs(String method) {
    String form = formAboutListing(publish("Assiettes"));

    assertThatItIsRefused(request(method, form, donor), 403, "Interdit", donor);
  }

  @ParameterizedTest
  @ValueSource(strings = {GET, POST})
  @Req({"S-05", "H-12"})
  void returns403WhenTheOfferIsTheirs(String method) {
    String offer = lots.create(http, contract, donor, publish("Verres"));
    String form = MessagingRequests.formAbout(contract, "lot", Urls.lastSegment(offer));

    assertThatItIsRefused(request(method, form, donor), 403, "Interdit", donor);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("S-02")
  void returns403AndStartsNothingWhenTheFormCarriesNoToken(String accept) {
    Http.Response refused =
        http.send(
            HttpMethod.POST,
            formAboutListing(publish("Assiettes")),
            TestUsers.fields("text", "Bonjour"),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.COOKIE,
            TestUsers.authCookie(TestUsers.login(http, contract, reader.account())));

    Refusals.assertRefused(refused, accept, 403, "Interdit");
    assertThatNothingWasStarted(refused, reader);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("H-06")
  void returns415AndStartsNothingWhenTheBodyIsJson(String accept) {
    Http.Response refused =
        http.send(
            HttpMethod.POST,
            formAboutListing(publish("Assiettes")),
            TestConversations.bodyOfAMessage("Bonjour"),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.AUTHORIZATION,
            reader.account().basic());

    Refusals.assertRefused(refused, accept, 415, "Type de média non pris en charge");
    assertThat(refused.headerValues(HttpHeaders.ACCEPT))
        .containsExactly(MediaType.APPLICATION_FORM_URLENCODED_VALUE);
    assertThatNothingWasStarted(refused, reader);
  }

  @Test
  @Req("H-05")
  void returns406AndStartsNothingWhenTheFormIsSentForJson() {
    String form = formAboutListing(publish("Assiettes"));

    Http.Response refused = submit(form, reader, MediaType.APPLICATION_JSON_VALUE, "Bonjour");

    Refusals.assertRefused(refused, MediaType.APPLICATION_JSON_VALUE, 406, "Non acceptable");
    assertThat(refused.headerValues(HttpHeaders.LINK))
        .singleElement()
        .asString()
        .contains("rel=\"alternate\"", "type=\"text/html\"");
    assertThatNothingWasStarted(refused, reader);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("H-04")
  void returns405WhenTheFormIsReplaced(String accept) {
    Http.Response refused =
        http.send(
            HttpMethod.PUT,
            formAboutListing(publish("Assiettes")),
            TestUsers.fields("text", "Bonjour"),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.AUTHORIZATION,
            reader.account().basic());

    Refusals.assertRefused(refused, accept, 405, "Méthode non autorisée");
    assertThat(AllowHeader.of(refused)).containsExactlyInAnyOrder("GET", "HEAD", "POST", "OPTIONS");
  }

  @Test
  @Req("H-12")
  void returns401ToAnAnonymousApiClientThatReadsTheForm() {
    Http.Response refused =
        http.get(
            formAboutListing(publish("Assiettes")),
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE);

    Refusals.assertChallenged(refused, MediaType.APPLICATION_JSON_VALUE);
  }

  @Test
  @Req("H-12")
  void leadsAnAnonymousBrowserToTheLoginAndBackToTheForm() {
    String form = formAboutListing(publish("Assiettes"));

    Http.Response answer = http.get(form, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    Refusals.assertLeadsToTheLogin(answer, http.url(contract.path("login")), form);
  }

  @Test
  @Req("H-12")
  void returns401ToAnAnonymousApiClientThatSendsTheForm() {
    Http.Response refused =
        submitAnonymously(formAboutListing(publish("Assiettes")), MediaType.APPLICATION_JSON_VALUE);

    Refusals.assertChallenged(refused, MediaType.APPLICATION_JSON_VALUE);
    assertThatNothingWasStarted(refused, donor);
  }

  /** A redirect repeats no form POST, so the way back is the page of the form. */
  @Test
  @Req("H-12")
  void leadsAnAnonymousBrowserThatSendsTheFormToTheLogin() {
    String form = formAboutListing(publish("Assiettes"));

    Http.Response answer = submitAnonymously(form, BROWSER_ACCEPT);

    Refusals.assertLeadsToTheLogin(answer, http.url(contract.path("login")), form);
    assertThat(MessagingRequests.conversationsOf(http, contract, donor)).isEmpty();
  }

  @Test
  @Req("H-12")
  void returnsToTheFormWithItsSubjectAfterTheLogin() throws IOException {
    String form = formAboutListing(publish("Assiettes"));
    Http.Response answer = submitAnonymously(form, BROWSER_ACCEPT);

    try (Browser browser = Browser.open(answer.header(HttpHeaders.LOCATION), "fr")) {
      browser
          .type("Identifiant", reader.account().username())
          .type("Mot de passe", reader.account().password())
          .press("Se connecter");

      assertThat(browser.url()).endsWith(form);
      assertThat(browser.heading()).isEqualTo("Commencer une conversation");
      assertThat(browser.hasLink("Assiettes")).isTrue();
    }
  }

  private Http.Response submitAnonymously(String form, String accept) {
    return MessagingRequests.submitAnonymously(http, contract, form, accept);
  }

  private void assertThatItIsRefused(
      Http.Response refused, int status, String title, TestUsers.Registered user) {
    Refusals.assertRefused(refused, BROWSER_ACCEPT, status, title);
    assertThat(refused.body()).doesNotContain("<form", "Exception");
    assertThatNothingWasStarted(refused, user);
  }

  private void assertThatNothingWasStarted(Http.Response refused, TestUsers.Registered user) {
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(MessagingRequests.conversationsOf(http, contract, user)).isEmpty();
  }

  private Http.Response request(String method, String form, TestUsers.Registered user) {
    return switch (method) {
      case GET -> MessagingRequests.open(http, form, user.account(), BROWSER_ACCEPT);
      case POST -> submit(form, user, BROWSER_ACCEPT, "Bonjour");
      default -> throw new IllegalArgumentException(method);
    };
  }

  private Http.Response submit(String form, TestUsers.Registered user, String accept, String text) {
    return MessagingRequests.submit(http, contract, form, user.account(), accept, text);
  }

  private String formAboutListing(String listing) {
    return MessagingRequests.formAbout(contract, "listing", Urls.lastSegment(listing));
  }

  private String publish(String title) {
    return published.publish(http, contract, donor.account(), TestLots.listingTitled(title));
  }
}
