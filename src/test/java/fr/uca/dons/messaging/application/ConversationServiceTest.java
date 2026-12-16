package fr.uca.dons.messaging.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.StartedConversation;
import fr.uca.dons.support.TestUsers;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.hateoas.MediaTypes;

/** Over HTTP, the lookup of the handler refuses a third user before the service sends. */
class ConversationServiceTest extends FunctionalTest {

  private final ConversationService conversations;
  private StartedConversation conversation;

  ConversationServiceTest(@Autowired ConversationService conversations) {
    this.conversations = conversations;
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
  @Req("S-05")
  void refusesTheMessageOfAThirdUser() {
    UUID stranger = UUID.fromString(TestUsers.register(http, contract, "stranger").id());
    UUID conversationId = UUID.fromString(conversation.id());

    assertThatThrownBy(() -> conversations.send(() -> stranger, conversationId, "Je le prends !"))
        .isInstanceOf(ConversationRefusal.NotFound.class);

    Http.Response page =
        conversation.read(
            http, contract.path("messages", conversation.id()), MediaTypes.HAL_JSON_VALUE);
    assertThat(JsonPath.<List<String>>read(page.body(), "$._embedded.item[*].text"))
        .containsExactly(StartedConversation.FIRST_TEXT);
  }
}
