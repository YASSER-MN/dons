package fr.uca.dons.messaging.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.AllowHeader;
import fr.uca.dons.support.EntityTags;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Refusals;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestConversations;
import fr.uca.dons.support.TestUsers;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

class MessageApiTest extends FunctionalTest {

  @Test
  @Req("F-12")
  void showsOneMessage() {
    Http.Response answer =
        read(
            TestUsers.CAMILLE,
            TestConversations.ABOUT_A_LISTING_ID,
            TestConversations.MARKUP_MESSAGE_ID,
            MediaTypes.HAL_JSON_VALUE);

    assertThat(answer.code()).isEqualTo(200);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(answer.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(answer.header(HttpHeaders.ETAG)).matches(EntityTags.STRONG);
    assertThat(JsonPath.<Map<String, Object>>read(answer.body(), "$"))
        .containsOnlyKeys("text", "createdAt", "_links");
    assertThat(JsonPath.<String>read(answer.body(), "$.text"))
        .isEqualTo("Oui, elle est <b>disponible</b>.");
    assertThat(JsonPath.<String>read(answer.body(), "$.createdAt"))
        .isEqualTo("2026-06-12T09:00:00Z");
    assertThat(link(answer, "self"))
        .isEqualTo(
            http.url(
                contract.path(
                    "message",
                    TestConversations.ABOUT_A_LISTING_ID,
                    TestConversations.MARKUP_MESSAGE_ID)));
    assertThat(link(answer, "author"))
        .isEqualTo(http.url(contract.path("user", TestUsers.DOMINIQUE_ID)));
    assertThat(link(answer, "collection"))
        .isEqualTo(http.url(contract.path("messages", TestConversations.ABOUT_A_LISTING_ID)));
  }

  /** The body tells a third user nothing that the body of an unknown id does not tell. */
  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"F-12", "H-11", "H-12"})
  void returns404ForAThirdUser(String accept) {
    TestUsers.Account stranger = TestUsers.register(http, contract, "stranger").account();
    String unknownId = UUID.randomUUID().toString();

    Http.Response refused =
        read(
            stranger,
            TestConversations.ABOUT_A_LISTING_ID,
            TestConversations.FIRST_MESSAGE_ID,
            accept);

    Refusals.assertRefused(refused, accept, 404, "Non trouvé");
    assertThat(refused.body().replace(TestConversations.FIRST_MESSAGE_ID, unknownId))
        .isEqualTo(read(stranger, TestConversations.ABOUT_A_LISTING_ID, unknownId, accept).body());
  }

  /** Camille reads both conversations, so only the path makes the message unknown. */
  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("H-11")
  void returns404WhenTheMessageBelongsToAnotherConversation(String accept) {
    Http.Response refused =
        read(
            TestUsers.CAMILLE,
            TestConversations.ABOUT_A_LISTING_ID,
            TestConversations.REQUEST_MESSAGE_ID,
            accept);

    Refusals.assertRefused(refused, accept, 404, "Non trouvé");
  }

  @Test
  @Req("H-12")
  void returns401ToAnAnonymousApiClient() {
    Http.Response refused =
        http.get(
            contract.path(
                "message",
                TestConversations.ABOUT_A_LISTING_ID,
                TestConversations.FIRST_MESSAGE_ID),
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE);

    Refusals.assertChallenged(refused, MediaType.APPLICATION_JSON_VALUE);
  }

  @Test
  @Req("H-12")
  void leadsAnAnonymousBrowserToTheLogin() {
    String path =
        contract.path(
            "message", TestConversations.ABOUT_A_LISTING_ID, TestConversations.FIRST_MESSAGE_ID);

    Http.Response answer = http.get(path, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    Refusals.assertLeadsToTheLogin(answer, http.url(contract.path("login")), path);
  }

  /** Camille is the author, so no other rule than the missing method refuses the write. */
  @ParameterizedTest
  @CsvSource({
    "PUT, " + MediaType.APPLICATION_JSON_VALUE,
    "PATCH, " + MediaType.APPLICATION_JSON_VALUE,
    "DELETE, " + MediaType.APPLICATION_JSON_VALUE,
    "PUT, '" + BROWSER_ACCEPT + "'",
    "PATCH, '" + BROWSER_ACCEPT + "'",
    "DELETE, '" + BROWSER_ACCEPT + "'"
  })
  @Req("H-04")
  void returns405WhenAWriteTriesToChangeAMessage(String method, String accept) {
    Http.Response before = readTheFirstMessage();

    Http.Response refused =
        http.send(
            HttpMethod.valueOf(method),
            contract.path(
                "message",
                TestConversations.ABOUT_A_LISTING_ID,
                TestConversations.FIRST_MESSAGE_ID),
            "{\"text\": \"Un autre texte\"}",
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    Refusals.assertRefused(refused, accept, 405, "Méthode non autorisée");
    assertThat(AllowHeader.of(refused)).containsExactly("GET", "HEAD", "OPTIONS");
    Http.Response after = readTheFirstMessage();
    assertThat(after.code()).isEqualTo(200);
    assertThat(after.body()).isEqualTo(before.body());
  }

  private Http.Response readTheFirstMessage() {
    return read(
        TestUsers.CAMILLE,
        TestConversations.ABOUT_A_LISTING_ID,
        TestConversations.FIRST_MESSAGE_ID,
        MediaTypes.HAL_JSON_VALUE);
  }

  private static String link(Http.Response answer, String relation) {
    return JsonPath.read(answer.body(), "$._links['" + relation + "'].href");
  }

  private Http.Response read(
      TestUsers.Account reader, String conversationId, String messageId, String accept) {
    return http.get(
        contract.path("message", conversationId, messageId),
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.AUTHORIZATION,
        reader.basic());
  }
}
