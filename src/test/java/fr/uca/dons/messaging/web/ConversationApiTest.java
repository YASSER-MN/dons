package fr.uca.dons.messaging.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.CreatedLots;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.PublishedListings;
import fr.uca.dons.support.Refusals;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestConversations;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestLots;
import fr.uca.dons.support.TestUsers;
import fr.uca.dons.support.Urls;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class ConversationApiTest extends FunctionalTest {

  private final PublishedListings published = new PublishedListings();
  private final CreatedLots lots = new CreatedLots();

  static Stream<Arguments> participants() {
    return Stream.of(
        arguments(TestUsers.CAMILLE, TestUsers.CAMILLE_ID),
        arguments(TestUsers.DOMINIQUE, TestUsers.DOMINIQUE_ID));
  }

  @ParameterizedTest
  @MethodSource("participants")
  @Req("F-12")
  void showsTheConversationToBothParticipants(TestUsers.Account participant, String participantId) {
    Http.Response answer =
        read(participant, TestConversations.ABOUT_A_LISTING_ID, MediaTypes.HAL_JSON_VALUE);

    assertThat(answer.code()).isEqualTo(200);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(JsonPath.<Map<String, Object>>read(answer.body(), "$"))
        .containsOnlyKeys("createdAt", "lastMessageAt", "_links");
    assertThat(JsonPath.<String>read(answer.body(), "$.createdAt"))
        .isEqualTo("2026-06-12T08:00:00Z");
    assertThat(JsonPath.<String>read(answer.body(), "$.lastMessageAt"))
        .isEqualTo("2026-06-12T09:00:00Z");
    assertThat(link(answer, "self"))
        .isEqualTo(http.url(contract.path("conversation", TestConversations.ABOUT_A_LISTING_ID)));
    assertThat(link(answer, "about"))
        .isEqualTo(http.url(contract.path("listing", TestListings.MARKUP_ID)));
    assertThat(link(answer, "dons:donor"))
        .isEqualTo(http.url(contract.path("user", TestUsers.DOMINIQUE_ID)));
    assertThat(link(answer, "dons:taker"))
        .isEqualTo(http.url(contract.path("user", TestUsers.CAMILLE_ID)));
    assertThat(link(answer, "collection"))
        .isEqualTo(http.url(contract.path("user-conversations", participantId)));
  }

  @Test
  void linksToTheMessages() {
    String messages = contract.path("messages", TestConversations.ABOUT_A_LISTING_ID);

    Http.Response answer =
        read(TestUsers.CAMILLE, TestConversations.ABOUT_A_LISTING_ID, MediaTypes.HAL_JSON_VALUE);
    Http.Response page =
        read(TestUsers.CAMILLE, TestConversations.ABOUT_A_LISTING_ID, BROWSER_ACCEPT);

    assertThat(answer.code()).isEqualTo(200);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(link(answer, "dons:messages")).isEqualTo(http.url(messages));
    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.body())
        .contains("<a href=\"" + http.url(messages) + "\">Messages de la conversation</a>");
  }

  /** The body tells a third user nothing that the body of an unknown id does not tell. */
  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"F-12", "H-11", "H-12"})
  void returns404ForAThirdUser(String accept) {
    TestUsers.Account stranger = TestUsers.register(http, contract, "stranger").account();
    String unknownId = UUID.randomUUID().toString();

    Http.Response refused = read(stranger, TestConversations.ABOUT_A_LISTING_ID, accept);

    Refusals.assertRefused(refused, accept, 404, "Non trouvé");
    assertThat(refused.body().replace(TestConversations.ABOUT_A_LISTING_ID, unknownId))
        .isEqualTo(read(stranger, unknownId, accept).body());
  }

  @Test
  @Req("H-12")
  void returns401ToAnAnonymousApiClient() {
    Http.Response refused =
        http.get(
            contract.path("conversation", TestConversations.ABOUT_A_LISTING_ID),
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE);

    Refusals.assertChallenged(refused, MediaType.APPLICATION_JSON_VALUE);
  }

  @Test
  @Req("H-12")
  void leadsAnAnonymousBrowserToTheLogin() {
    String path = contract.path("conversation", TestConversations.ABOUT_A_LISTING_ID);

    Http.Response answer = http.get(path, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    Refusals.assertLeadsToTheLogin(answer, http.url(contract.path("login")), path);
  }

  @Test
  void hasNoSubjectLinkWhenTheListingIsDeleted() {
    TestUsers.Account donor = TestUsers.register(http, contract, "goner").account();
    TestUsers.Account reader = TestUsers.register(http, contract, "asker").account();
    String listing = published.publish(http, contract, donor, TestLots.listingTitled("Lampes"));
    String conversation =
        TestConversations.start(
            http,
            contract,
            reader,
            TestConversations.bodyAboutListing(Urls.lastSegment(listing), "Encore là ?"));

    published.delete(http, donor, listing);

    assertThatItHasNoSubject(conversation, reader);
  }

  @Test
  void hasNoSubjectLinkWhenTheLotIsDeleted() {
    TestUsers.Registered donor = TestUsers.register(http, contract, "lotgoner");
    TestUsers.Account reader = TestUsers.register(http, contract, "lotasker").account();
    String listing =
        published.publish(http, contract, donor.account(), TestLots.listingTitled("Chaises"));
    String offer = lots.create(http, contract, donor, listing);
    String conversation =
        TestConversations.start(
            http,
            contract,
            reader,
            TestConversations.bodyAboutLot(Urls.lastSegment(offer), "Encore là ?"));

    lots.deleteAll(http);
    published.delete(http, donor.account(), listing);

    assertThatItHasNoSubject(conversation, reader);
  }

  private void assertThatItHasNoSubject(String conversation, TestUsers.Account reader) {
    Http.Response answer = read(reader, Urls.lastSegment(conversation), MediaTypes.HAL_JSON_VALUE);

    assertThat(answer.code()).isEqualTo(200);
    assertThat(JsonPath.<Map<String, Object>>read(answer.body(), "$._links"))
        .doesNotContainKey("about")
        .containsKeys("self", "dons:donor", "dons:taker", "collection");
  }

  private static String link(Http.Response answer, String relation) {
    return JsonPath.read(answer.body(), "$._links['" + relation + "'].href");
  }

  private Http.Response read(TestUsers.Account reader, String conversationId, String accept) {
    return http.get(
        contract.path("conversation", conversationId),
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.AUTHORIZATION,
        reader.basic());
  }
}
