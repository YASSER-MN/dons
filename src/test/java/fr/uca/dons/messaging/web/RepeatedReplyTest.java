package fr.uca.dons.messaging.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.MessagingRequests;
import fr.uca.dons.support.StartedConversation;
import fr.uca.dons.support.TestConversations;
import fr.uca.dons.support.TestLots;
import fr.uca.dons.support.TestUsers;
import fr.uca.dons.support.Urls;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;

/** The form that answers a conversation, posted again with the id of a message. */
class RepeatedReplyTest extends FunctionalTest {

  private static final String REPLY = "Oui, passez samedi.";

  private final String messageId = UUID.randomUUID().toString();
  private StartedConversation conversation;

  @BeforeEach
  void startAConversation() {
    conversation = StartedConversation.start(http, contract);
  }

  @AfterEach
  void deleteTheListings() {
    conversation.deleteTheListing(http);
  }

  @Test
  void sendsOneMessageWhenTheSameFormIsPostedTwice() {
    String first = locationOf(reply(conversation.donor(), messageId, REPLY));

    String second = locationOf(reply(conversation.donor(), messageId, REPLY));

    assertThat(second).isEqualTo(first);
    assertThat(conversation.texts(http, contract))
        .containsExactly(REPLY, StartedConversation.FIRST_TEXT);
  }

  @Test
  void storesANewMessageWhenTheTextChanged() {
    String first = locationOf(reply(conversation.donor(), messageId, REPLY));

    String second = locationOf(reply(conversation.donor(), messageId, "Non, dimanche."));

    assertThat(second).isNotEqualTo(first);
    assertThat(conversation.texts(http, contract))
        .containsExactlyInAnyOrder("Non, dimanche.", REPLY, StartedConversation.FIRST_TEXT);
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "pas-un-id"})
  void storesANewMessageWhenTheIdIsMalformed(String unusable) {
    String first = locationOf(reply(conversation.donor(), unusable, REPLY));

    String second = locationOf(reply(conversation.donor(), unusable, REPLY));

    assertThat(second).isNotEqualTo(first);
    assertThat(conversation.texts(http, contract))
        .containsExactly(REPLY, REPLY, StartedConversation.FIRST_TEXT);
  }

  @Test
  void storesANewMessageWhenTheIdIsMissing() {
    Http.Response answer =
        MessagingRequests.submit(
            http,
            contract,
            formOf(conversation.id()),
            conversation.donor().account(),
            BROWSER_ACCEPT,
            REPLY);

    locationOf(answer);
    assertThat(conversation.texts(http, contract))
        .containsExactly(REPLY, StartedConversation.FIRST_TEXT);
  }

  @Test
  void storesANewMessageWhenTheIdIsOfAnotherAuthor() {
    String first = locationOf(reply(conversation.donor(), messageId, REPLY));

    String second = locationOf(reply(conversation.taker(), messageId, REPLY));

    assertThat(second).isNotEqualTo(first);
    assertThat(authorOf(second))
        .isEqualTo(http.url(contract.path("user", conversation.taker().id())));
    assertThat(authorOf(first))
        .isEqualTo(http.url(contract.path("user", conversation.donor().id())));
  }

  @Test
  void storesANewMessageWhenTheIdIsOfAnotherConversation() {
    String otherConversation = startAnotherConversationOfTheSameUsers();
    locationOf(
        MessagingRequests.submitReply(
            http,
            contract,
            formOf(otherConversation),
            conversation.donor().account(),
            messageId,
            REPLY));

    String location = locationOf(reply(conversation.donor(), messageId, REPLY));

    assertThat(location)
        .isEqualTo(
            http.url(contract.path("message", conversation.id(), Urls.lastSegment(location))));
    assertThat(Urls.lastSegment(location)).isNotEqualTo(messageId);
    assertThat(conversation.texts(http, contract))
        .containsExactly(REPLY, StartedConversation.FIRST_TEXT);
  }

  private String startAnotherConversationOfTheSameUsers() {
    String listing =
        conversation
            .published()
            .publish(
                http, contract, conversation.donor().account(), TestLots.listingTitled("Table"));
    return Urls.lastSegment(
        TestConversations.start(
            http,
            contract,
            conversation.taker().account(),
            TestConversations.bodyAboutListing(
                Urls.lastSegment(listing), StartedConversation.FIRST_TEXT)));
  }

  private Http.Response reply(TestUsers.Registered writer, String id, String text) {
    return MessagingRequests.submitReply(
        http, contract, formOf(conversation.id()), writer.account(), id, text);
  }

  private String formOf(String conversationId) {
    return contract.path("message-create-form", conversationId);
  }

  private static String locationOf(Http.Response answer) {
    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.headerValues(HttpHeaders.LOCATION)).hasSize(1);
    assertThat(answer.body()).isEmpty();
    return answer.header(HttpHeaders.LOCATION);
  }

  private String authorOf(String message) {
    Http.Response read = conversation.read(http, message, MediaTypes.HAL_JSON_VALUE);
    assertThat(read.code()).isEqualTo(200);
    return JsonPath.read(read.body(), "$._links.author.href");
  }
}
