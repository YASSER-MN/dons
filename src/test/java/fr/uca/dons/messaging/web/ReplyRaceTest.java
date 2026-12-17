package fr.uca.dons.messaging.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.messaging.application.ConcurrentReply;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.MessagingRequests;
import fr.uca.dons.support.StartedConversation;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;

/** The same form arrives a second time after the checks of the first post, before its insert. */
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
    concurrent.sendDuringTheNextInsert(() -> reply(messageId));

    Http.Response first = reply(messageId);

    Http.Response second = concurrent.answer();
    assertThat(first.code()).isEqualTo(303);
    assertThat(second.code()).isEqualTo(303);
    assertThat(second.headerValues(HttpHeaders.LOCATION))
        .containsExactly(first.header(HttpHeaders.LOCATION));
    assertThat(conversation.texts(http, contract))
        .containsExactly(REPLY, StartedConversation.FIRST_TEXT);
  }

  private Http.Response reply(String messageId) {
    return MessagingRequests.submitReply(
        http,
        contract,
        contract.path("message-create-form", conversation.id()),
        conversation.donor().account(),
        messageId,
        REPLY);
  }
}
