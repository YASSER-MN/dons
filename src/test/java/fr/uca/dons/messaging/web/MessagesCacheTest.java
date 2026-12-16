package fr.uca.dons.messaging.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.EntityTags;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.StartedConversation;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class MessagesCacheTest extends FunctionalTest {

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
  @ValueSource(
      strings = {
        MediaTypes.HAL_FORMS_JSON_VALUE,
        MediaTypes.HAL_JSON_VALUE,
        MediaType.APPLICATION_JSON_VALUE
      })
  void givesAStrongTagToTheAcceptedJsonType(String accept) {
    Http.Response answer = conversation.read(http, messages, accept);

    assertThat(answer.code()).isEqualTo(200);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.parseMediaType(accept)))
        .isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(answer.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(answer.header(HttpHeaders.ETAG)).matches(EntityTags.STRONG);
    assertThat(answer.body()).contains("\"text\":\"" + StartedConversation.FIRST_TEXT + "\"");
  }

  @Test
  void givesAWeakTagToThePage() {
    Http.Response page = conversation.read(http, messages, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(page.header(HttpHeaders.ETAG)).startsWith("W/\"");
    assertThat(page.body()).contains(StartedConversation.FIRST_TEXT);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaTypes.HAL_JSON_VALUE, BROWSER_ACCEPT})
  void changesItsTagWhenAMessageIsSent(String accept) {
    Http.Response before = conversation.read(http, messages, accept);

    conversation.send(http, contract, "Je passe samedi.");

    Http.Response after = readWhenChanged(accept, before);
    assertThat(after.code()).isEqualTo(200);
    assertThat(after.header(HttpHeaders.ETAG)).isNotEqualTo(before.header(HttpHeaders.ETAG));
    assertThat(after.body()).contains("Je passe samedi.");
  }

  /** RFC 9110, section 15.4.5: a 304 carries the headers that a 200 would have sent. */
  @ParameterizedTest
  @ValueSource(strings = {MediaTypes.HAL_FORMS_JSON_VALUE, BROWSER_ACCEPT})
  @Req("H-08")
  void returns304WithTheHeadersOfTheOkWhenTagIsCurrent(String accept) {
    Http.Response ok = conversation.read(http, messages, accept);

    Http.Response notModified = readWhenChanged(accept, ok);

    assertThat(notModified.code()).isEqualTo(304);
    for (String name :
        List.of(
            HttpHeaders.ETAG,
            HttpHeaders.CACHE_CONTROL,
            HttpHeaders.CONTENT_LANGUAGE,
            HttpHeaders.LINK,
            HttpHeaders.VARY)) {
      assertThat(notModified.headerValues(name)).as(name).isEqualTo(ok.headerValues(name));
    }
    assertThat(notModified.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("private, no-cache");
    assertThat(notModified.body()).isEmpty();
  }

  private Http.Response readWhenChanged(String accept, Http.Response known) {
    return http.get(
        messages,
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.AUTHORIZATION,
        conversation.taker().account().basic(),
        HttpHeaders.IF_NONE_MATCH,
        known.header(HttpHeaders.ETAG));
  }
}
