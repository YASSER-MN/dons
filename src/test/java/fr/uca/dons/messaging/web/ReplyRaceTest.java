package fr.uca.dons.messaging.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.messaging.application.ConcurrentReply;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.MessagingRequests;
import fr.uca.dons.support.StartedConversation;
import fr.uca.dons.support.Urls;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;

/** A message id arrives a second time after the checks of the first post, before its insert. */
@Import(ConcurrentReply.class)
class ReplyRaceTest extends FunctionalTest {

  private static final String REPLY = "Oui, passez samedi.";

  private final ConcurrentReply concurrent;
  private StartedConversation conversation;

  ReplyRaceTest(@Autowired ConcurrentReply concurrent) {
    this.concurrent = concurrent;
  }

  @BeforeEach
  void startAConversation() {
    conversation = StartedConversation.start(http, contract);
  }

  @AfterEach
  void deleteTheListing() {
    conversation.deleteTheListing(http);
  }

  @Test
  void sendsOneMessageWhenTwoPostsArriveTogether() {
    String messageId = UUID.randomUUID().toString();
    concurrent.sendDuringTheNextInsert(() -> replyIn(conversation, messageId));

    Http.Response first = replyIn(conversation, messageId);

    Http.Response second = concurrent.answer();
    assertThat(first.code()).isEqualTo(303);
    assertThat(second.code()).isEqualTo(303);
    assertThat(second.headerValues(HttpHeaders.LOCATION))
        .containsExactly(first.header(HttpHeaders.LOCATION));
    assertThat(conversation.texts(http, contract))
        .containsExactly(REPLY, StartedConversation.FIRST_TEXT);
  }

  @Test
  void storesBothMessagesWhenOneIdArrivesInTwoConversations() {
    StartedConversation other = conversation.startAnother(http, contract);
    String messageId = UUID.randomUUID().toString();
    concurrent.completeDuringTheNextInsert(() -> replyIn(other, messageId));

    Http.Response first = replyIn(conversation, messageId);

    Http.Response second = concurrent.answer();
    assertThat(second.code()).isEqualTo(303);
    assertThat(second.headerValues(HttpHeaders.LOCATION))
        .containsExactly(http.url(contract.path("message", other.id(), messageId)));
    assertThat(first.code()).isEqualTo(303);
    String freshId = Urls.lastSegment(first.header(HttpHeaders.LOCATION));
    assertThat(freshId).isNotEqualTo(messageId);
    assertThat(first.headerValues(HttpHeaders.LOCATION))
        .containsExactly(http.url(contract.path("message", conversation.id(), freshId)));
    assertThat(conversation.texts(http, contract))
        .containsExactly(REPLY, StartedConversation.FIRST_TEXT);
    assertThat(other.texts(http, contract)).containsExactly(REPLY, StartedConversation.FIRST_TEXT);
  }

  private Http.Response replyIn(StartedConversation target, String messageId) {
    return MessagingRequests.submitReply(
        http,
        contract,
        contract.path("message-create-form", target.id()),
        target.donor().account(),
        messageId,
        REPLY);
  }
}
