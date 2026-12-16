package fr.uca.dons.messaging.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.CreatedLots;
import fr.uca.dons.support.EntityTags;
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

class MessageCreationTest extends FunctionalTest {

  private static final String QUESTION = "Toujours disponible ?";

  private final PublishedListings published = new PublishedListings();
  private final CreatedLots lots = new CreatedLots();
  private TestUsers.Registered donor;
  private TestUsers.Registered reader;
  private String listing;
  private String conversation;

  @BeforeEach
  void startAConversation() {
    donor = TestUsers.register(http, contract, "answeringdonor");
    reader = TestUsers.register(http, contract, "answeringreader");
    listing = publish("Assiettes");
    conversation = startAbout(listing);
  }

  @AfterEach
  void deleteTheLotsAndTheListings() {
    lots.deleteAll(http);
    published.deleteAll(http, donor.account());
  }

  @Test
  @Req("F-12")
  void letsTheTwoParticipantsAnswerEachOther() {
    Http.Response answer = send(donor, "Oui, passez samedi.", MediaTypes.HAL_JSON_VALUE);
    Http.Response thanks = send(reader, "Merci, à samedi.", MediaTypes.HAL_JSON_VALUE);

    assertThatItWasSent(answer, donor, "Oui, passez samedi.");
    assertThatItWasSent(thanks, reader, "Merci, à samedi.");
    assertThat(textsReadBy(donor))
        .containsExactly("Merci, à samedi.", "Oui, passez samedi.", QUESTION);
    assertThat(textsReadBy(reader))
        .containsExactly("Merci, à samedi.", "Oui, passez samedi.", QUESTION);
  }

  @Test
  void movesTheConversationToTheTop() {
    String older = http.url(contract.path("conversation", conversation));
    String newer = http.url(contract.path("conversation", startAbout(publish("Verres"))));
    assertThat(conversationsOf(donor)).containsExactly(newer, older);

    send(donor, "Oui, passez samedi.", MediaTypes.HAL_JSON_VALUE);

    assertThat(conversationsOf(donor)).containsExactly(older, newer);
    assertThat(conversationsOf(reader)).containsExactly(older, newer);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"F-12", "H-11", "H-12", "S-05"})
  void returns404ForAThirdUser(String accept) {
    TestUsers.Registered stranger = TestUsers.register(http, contract, "stranger");

    Http.Response refused = send(stranger, "Je le prends !", accept);

    Refusals.assertRefused(refused, accept, 404, "Non trouvé");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(textsReadBy(reader)).containsExactly(QUESTION);
  }

  /** A 422 would tell a third user that the conversation exists. */
  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("H-11")
  void returns404ForAThirdUserWhoseTextBreaksARule(String accept) {
    TestUsers.Registered stranger = TestUsers.register(http, contract, "stranger");

    Http.Response refused = send(stranger, " ", accept);

    Refusals.assertRefused(refused, accept, 404, "Non trouvé");
  }

  @Test
  void returns201WhenTheListingIsGiven() {
    published.give(http, donor.account(), listing);

    assertThatBothCanWrite();
  }

  @Test
  void returns201WhenTheListingIsDeleted() {
    published.delete(http, donor.account(), listing);

    assertThatBothCanWrite();
  }

  @Test
  void returns201WhenTheLotIsDeleted() {
    String lot = lots.create(http, contract, reader, listing);
    conversation = start(TestConversations.bodyAboutLot(Urls.lastSegment(lot), QUESTION));
    lots.deleteAll(http);

    assertThatBothCanWrite();
  }

  static Stream<Arguments> textsThatBreakARule() {
    String noText = "Le message est obligatoire.";
    return Stream.of(
            inBothFormats("{}", noText),
            inBothFormats(TestConversations.bodyOfAMessage(" \\n "), noText),
            inBothFormats(
                TestConversations.bodyOfAMessage("m".repeat(4001)),
                "Le message compte au plus 4000 caractères."),
            inBothFormats(
                TestConversations.bodyOfAMessage("Bon\\u0007jour"),
                "Le message ne contient aucun caractère invalide, ni caractère de contrôle autre"
                    + " que la tabulation et le retour à la ligne."))
        .flatMap(refusal -> refusal);
  }

  private static Stream<Arguments> inBothFormats(String body, String detail) {
    return Stream.of(MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT)
        .map(accept -> arguments(accept, body, detail));
  }

  @ParameterizedTest
  @MethodSource("textsThatBreakARule")
  void returns422WhenTheTextBreaksARule(String accept, String body, String detail) {
    Http.Response refused = post(reader, body, accept);

    Refusals.assertInvalid(refused, accept, "#/text", detail);
    assertThat(textsReadBy(reader)).containsExactly(QUESTION);
  }

  private void assertThatItWasSent(Http.Response answer, TestUsers.Registered author, String text) {
    assertThat(answer.code()).isEqualTo(201);
    String location = answer.header(HttpHeaders.LOCATION);
    assertThat(location)
        .isEqualTo(http.url(contract.path("message", conversation, Urls.lastSegment(location))));
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(answer.header(HttpHeaders.ETAG)).matches(EntityTags.STRONG);
    assertThat(JsonPath.<String>read(answer.body(), "$.text")).isEqualTo(text);
    assertThat(JsonPath.<String>read(answer.body(), "$._links.self.href")).isEqualTo(location);
    assertThat(JsonPath.<String>read(answer.body(), "$._links.author.href"))
        .isEqualTo(http.url(contract.path("user", author.id())));
  }

  private void assertThatBothCanWrite() {
    assertThat(send(reader, "Et maintenant ?", MediaTypes.HAL_JSON_VALUE).code()).isEqualTo(201);
    assertThat(send(donor, "Trop tard.", MediaTypes.HAL_JSON_VALUE).code()).isEqualTo(201);
    assertThat(textsReadBy(reader)).containsExactly("Trop tard.", "Et maintenant ?", QUESTION);
  }

  private String publish(String title) {
    return published.publish(http, contract, donor.account(), TestLots.listingTitled(title));
  }

  private String startAbout(String listingUrl) {
    return start(TestConversations.bodyAboutListing(Urls.lastSegment(listingUrl), QUESTION));
  }

  private String start(String body) {
    return Urls.lastSegment(TestConversations.start(http, contract, reader.account(), body));
  }

  private List<String> conversationsOf(TestUsers.Registered participant) {
    return JsonPath.read(
        read(participant, contract.path("user-conversations", participant.id())).body(),
        "$._embedded.item[*]._links.self.href");
  }

  private List<String> textsReadBy(TestUsers.Registered participant) {
    return JsonPath.read(
        read(participant, contract.path("messages", conversation)).body(),
        "$._embedded.item[*].text");
  }

  private Http.Response read(TestUsers.Registered participant, String path) {
    return http.get(
        path,
        HttpHeaders.ACCEPT,
        MediaTypes.HAL_JSON_VALUE,
        HttpHeaders.AUTHORIZATION,
        participant.account().basic());
  }

  private Http.Response send(TestUsers.Registered writer, String text, String accept) {
    return post(writer, TestConversations.bodyOfAMessage(text), accept);
  }

  private Http.Response post(TestUsers.Registered writer, String body, String accept) {
    return http.send(
        HttpMethod.POST,
        contract.path("messages", conversation),
        body,
        HttpHeaders.CONTENT_TYPE,
        MediaType.APPLICATION_JSON_VALUE,
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.AUTHORIZATION,
        writer.account().basic());
  }
}
