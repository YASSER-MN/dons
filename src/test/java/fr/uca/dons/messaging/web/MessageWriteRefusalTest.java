package fr.uca.dons.messaging.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.Alternates;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Refusals;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.StartedConversation;
import fr.uca.dons.support.TestConversations;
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

class MessageWriteRefusalTest extends FunctionalTest {

  private StartedConversation conversation;
  private String messages;

  @BeforeEach
  void startAConversation() {
    conversation = StartedConversation.start(http, contract);
    messages = contract.path("messages", conversation.id());
  }

  @AfterEach
  void deleteTheListing() {
    conversation.deleteTheListing(http);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("H-12")
  void returns401WhenCredentialsAreMissing(String accept) {
    Http.Response refused =
        http.send(
            HttpMethod.POST,
            messages,
            TestConversations.bodyOfAMessage("Bonjour"),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            accept);

    Refusals.assertChallenged(refused, accept);
    assertThatNothingWasSent(refused);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  void returns400WhenTheBodyIsNoJson(String accept) {
    Http.Response refused = post("{\"text\": ", MediaType.APPLICATION_JSON_VALUE, accept);

    Refusals.assertRefused(refused, accept, 400, "Requête incorrecte");
    assertThatNothingWasSent(refused);
  }

  @Test
  @Req("H-05")
  void returns406AndSendsNothingWhenAcceptIsRefused() {
    Http.Response refused =
        post(
            TestConversations.bodyOfAMessage("Bonjour"),
            MediaType.APPLICATION_JSON_VALUE,
            MediaType.TEXT_HTML_VALUE);

    Refusals.assertRefused(refused, BROWSER_ACCEPT, 406, "Non acceptable");
    Alternates.assertTheAlternates(
        http.url(messages),
        refused.headerValues(HttpHeaders.LINK),
        List.of(MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE));
    assertThatNothingWasSent(refused);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("H-06")
  void returns415AndSendsNothingWhenMediaTypeIsWrong(String accept) {
    Http.Response refused =
        post("<message><text>Bonjour</text></message>", MediaType.APPLICATION_XML_VALUE, accept);

    Refusals.assertRefused(refused, accept, 415, "Type de média non pris en charge");
    assertThat(refused.headerValues(HttpHeaders.ACCEPT))
        .containsExactly(MediaType.APPLICATION_JSON_VALUE);
    assertThatNothingWasSent(refused);
  }

  private void assertThatNothingWasSent(Http.Response refused) {
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    Http.Response page = conversation.read(http, messages, MediaTypes.HAL_JSON_VALUE);
    assertThat(JsonPath.<List<String>>read(page.body(), "$._embedded.item[*].text"))
        .containsExactly(StartedConversation.FIRST_TEXT);
  }

  private Http.Response post(String body, String contentType, String accept) {
    return http.send(
        HttpMethod.POST,
        messages,
        body,
        HttpHeaders.CONTENT_TYPE,
        contentType,
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.AUTHORIZATION,
        conversation.taker().account().basic());
  }
}
