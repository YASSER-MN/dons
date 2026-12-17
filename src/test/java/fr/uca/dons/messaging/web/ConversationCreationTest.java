package fr.uca.dons.messaging.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import com.jayway.jsonpath.JsonPath;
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

class ConversationCreationTest extends FunctionalTest {

  private final PublishedListings published = new PublishedListings();
  private final CreatedLots lots = new CreatedLots();
  private TestUsers.Registered donor;
  private TestUsers.Registered reader;

  @BeforeEach
  void registerTheDonorAndAReader() {
    donor = TestUsers.register(http, contract, "talkdonor");
    reader = TestUsers.register(http, contract, "talkreader");
  }

  @AfterEach
  void deleteTheLotsAndTheListings() {
    lots.deleteAll(http);
    published.deleteAll(http, donor.account());
  }

  @Test
  @Req("F-12")
  void returns201WhenAReaderWritesToTheDonorOfAListing() {
    String plates = publish("Assiettes");

    Http.Response answer =
        create(
            reader,
            TestConversations.bodyAboutListing(Urls.lastSegment(plates), "Est-ce disponible ?"));

    assertThat(answer.code()).isEqualTo(201);
    String location = answer.header(HttpHeaders.LOCATION);
    String id = Urls.lastSegment(location);
    assertThat(id).matches("[0-9a-f-]{36}");
    assertThat(location).isEqualTo(http.url(contract.path("conversation", id)));
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(answer.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(link(answer, "self")).isEqualTo(location);
    assertThat(link(answer, "about")).isEqualTo(plates);
    assertThat(link(answer, "dons:donor")).isEqualTo(http.url(contract.path("user", donor.id())));
    assertThat(link(answer, "dons:taker")).isEqualTo(http.url(contract.path("user", reader.id())));
  }

  @Test
  @Req("F-12")
  void returns201WhenAReaderWritesAboutAnOffer() {
    String offer = lots.create(http, contract, donor, publish("Verres"));

    Http.Response answer =
        create(reader, TestConversations.bodyAboutLot(Urls.lastSegment(offer), "Encore là ?"));

    assertThat(answer.code()).isEqualTo(201);
    assertThatItIsAbout(answer, offer);
  }

  @Test
  @Req("F-12")
  void returns201WhenTheCreatorOfARequestWritesFirst() {
    String request = lots.create(http, contract, reader, publish("Couverts"));

    Http.Response answer =
        create(reader, TestConversations.bodyAboutLot(Urls.lastSegment(request), "Je passe ?"));

    assertThat(answer.code()).isEqualTo(201);
    assertThatItIsAbout(answer, request);
  }

  @Test
  @Req("F-12")
  void returns201WhenTheDonorOfARequestWritesFirst() {
    String request = lots.create(http, contract, reader, publish("Casseroles"));

    Http.Response answer =
        create(donor, TestConversations.bodyAboutLot(Urls.lastSegment(request), "Venez demain."));

    assertThat(answer.code()).isEqualTo(201);
    assertThatItIsAbout(answer, request);
  }

  /** The same count as in the form, where a browser sends CRLF. */
  @Test
  void countsACarriageReturnAndLineFeedAsOneCharacter() {
    String plates = Urls.lastSegment(publish("Assiettes"));
    String text = "Bonjour,\\r\\n" + "m".repeat(3991);

    Http.Response answer = create(reader, TestConversations.bodyAboutListing(plates, text));

    assertThat(answer.code()).isEqualTo(201);
    Http.Response messages =
        http.get(
            contract.path("messages", Urls.lastSegment(answer.header(HttpHeaders.LOCATION))),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            donor.account().basic());
    assertThat(JsonPath.<List<String>>read(messages.body(), "$._embedded.item[*].text"))
        .containsExactly("Bonjour,\n" + "m".repeat(3991));
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  void returns409WithALinkToTheExistingConversation(String accept) {
    String body = TestConversations.bodyAboutListing(Urls.lastSegment(publish("Tasses")), "Et ?");
    String existing = create(reader, body).header(HttpHeaders.LOCATION);

    Http.Response refused = create(reader, body, accept);

    assertThatItLeadsTo(refused, accept, existing);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  void returns409WhenTheOtherParticipantOfARequestHasWritten(String accept) {
    String request = Urls.lastSegment(lots.create(http, contract, reader, publish("Bols")));
    String existing =
        create(reader, TestConversations.bodyAboutLot(request, "Je passe ?"))
            .header(HttpHeaders.LOCATION);

    Http.Response refused =
        create(donor, TestConversations.bodyAboutLot(request, "Venez demain."), accept);

    assertThatItLeadsTo(refused, accept, existing);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  void returns409WhenTheListingIsGiven(String accept) {
    String plates = publish("Plats");
    published.give(http, donor.account(), plates);

    Http.Response refused =
        create(
            reader,
            TestConversations.bodyAboutListing(Urls.lastSegment(plates), "Trop tard ?"),
            accept);

    Refusals.assertConflictOfType(
        refused, accept, http.url(contract.path("problem", "given-listing")), "Annonce donnée");
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(refused.headerValues(HttpHeaders.LINK)).isEmpty();
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  void leadsToTheExistingConversationWhenTheListingIsGivenSince(String accept) {
    String plates = publish("Saladiers");
    String body = TestConversations.bodyAboutListing(Urls.lastSegment(plates), "Et ?");
    String existing = create(reader, body).header(HttpHeaders.LOCATION);
    published.give(http, donor.account(), plates);

    Http.Response refused = create(reader, body, accept);

    assertThatItLeadsTo(refused, accept, existing);
  }

  static Stream<Arguments> subjectsThatTheReaderCannotFind() {
    String noListing = "Aucune annonce n'a cet identifiant.";
    return Stream.of(
            inBothFormats(
                TestConversations.bodyAboutListing(TestListings.NO_SUCH_ID, "Bonjour"),
                "#/listing",
                noListing),
            inBothFormats(
                TestConversations.bodyAboutListing(TestListings.DELETED_ID, "Bonjour"),
                "#/listing",
                noListing),
            inBothFormats(
                TestConversations.bodyAboutLot(TestListings.NO_SUCH_ID, "Bonjour"),
                "#/lot",
                "Aucun lot n'a cet identifiant."))
        .flatMap(refusal -> refusal);
  }

  static Stream<Arguments> inputsThatBreakARule() {
    String oneSubject = "Nommez une annonce ou un lot, et pas les deux.";
    String noText = "Le message est obligatoire.";
    return Stream.of(
            inBothFormats("{\"text\": \"Bonjour\"}", "#/listing", oneSubject),
            inBothFormats(
                "{\"listing\": \"%s\", \"lot\": \"%s\", \"text\": \"Bonjour\"}"
                    .formatted(TestListings.MARKUP_ID, TestLots.TIE_LOWER_ID),
                "#/listing",
                oneSubject),
            inBothFormats(
                "{\"listing\": \"%s\"}".formatted(TestListings.MARKUP_ID), "#/text", noText),
            inBothFormats(aboutAListing(" \\n "), "#/text", noText),
            inBothFormats(
                aboutAListing("m".repeat(4001)),
                "#/text",
                "Le message compte au plus 4000 caractères."),
            inBothFormats(
                aboutAListing("Bon\\u0007jour"),
                "#/text",
                "Le message ne contient aucun caractère invalide, ni caractère de contrôle autre"
                    + " que la tabulation et le retour à la ligne."))
        .flatMap(refusal -> refusal);
  }

  private static String aboutAListing(String text) {
    return TestConversations.bodyAboutListing(TestListings.MARKUP_ID, text);
  }

  private static Stream<Arguments> inBothFormats(String body, String pointer, String detail) {
    return Stream.of(MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT)
        .map(accept -> arguments(accept, body, pointer, detail));
  }

  @ParameterizedTest
  @MethodSource("inputsThatBreakARule")
  void returns422WhenTheInputBreaksARule(
      String accept, String body, String pointer, String detail) {
    Refusals.assertInvalid(create(reader, body, accept), accept, pointer, detail);
  }

  @ParameterizedTest
  @MethodSource("subjectsThatTheReaderCannotFind")
  void returns422WhenTheSubjectIsUnknown(
      String accept, String body, String pointer, String detail) {
    Refusals.assertInvalid(create(reader, body, accept), accept, pointer, detail);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("S-05")
  void returns422WhenTheLotIsARequestOfOthers(String accept) {
    String body = TestConversations.bodyAboutLot(TestLots.DOMINIQUE_REQUEST_ID, "Bonjour");

    Http.Response refused = create(reader, body, accept);

    Refusals.assertInvalid(refused, accept, "#/lot", "Aucun lot n'a cet identifiant.");
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  void returns422WhenTheDonorWritesAboutTheirListing(String accept) {
    String body = TestConversations.bodyAboutListing(Urls.lastSegment(publish("Pots")), "Moi ?");

    Http.Response refused = create(donor, body, accept);

    Refusals.assertInvalid(
        refused, accept, "#/listing", "Cette annonce est la vôtre : personne n'est à contacter.");
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  void returns422WhenTheDonorWritesAboutTheirOffer(String accept) {
    String offer = lots.create(http, contract, donor, publish("Vases"));

    Http.Response refused =
        create(donor, TestConversations.bodyAboutLot(Urls.lastSegment(offer), "Moi ?"), accept);

    Refusals.assertInvalid(
        refused, accept, "#/lot", "Ce lot est votre offre : personne n'est à contacter.");
  }

  private void assertThatItLeadsTo(Http.Response refused, String accept, String existing) {
    Refusals.assertConflictOfType(
        refused,
        accept,
        http.url(contract.path("problem", "conversation-exists")),
        "Conversation existante");
    assertThat(refused.headerValues(HttpHeaders.LINK))
        .containsExactly("<" + existing + ">;rel=\"related\"");
    assertThat(MessagingRequests.conversationsOf(http, contract, reader)).containsExactly(existing);
  }

  private void assertThatItIsAbout(Http.Response answer, String lot) {
    assertThat(link(answer, "about")).isEqualTo(lot);
    assertThat(link(answer, "dons:donor")).isEqualTo(http.url(contract.path("user", donor.id())));
    assertThat(link(answer, "dons:taker")).isEqualTo(http.url(contract.path("user", reader.id())));
  }

  private String publish(String title) {
    return published.publish(http, contract, donor.account(), TestLots.listingTitled(title));
  }

  private Http.Response create(TestUsers.Registered writer, String body) {
    return create(writer, body, MediaTypes.HAL_JSON_VALUE);
  }

  private Http.Response create(TestUsers.Registered writer, String body, String accept) {
    return http.send(
        HttpMethod.POST,
        contract.path("conversations"),
        body,
        HttpHeaders.CONTENT_TYPE,
        MediaType.APPLICATION_JSON_VALUE,
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.AUTHORIZATION,
        writer.account().basic());
  }

  private static String link(Http.Response answer, String relation) {
    return JsonPath.read(answer.body(), "$._links['" + relation + "'].href");
  }
}
