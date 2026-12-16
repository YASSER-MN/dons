package fr.uca.dons.messaging.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Alternates;
import fr.uca.dons.support.EntityTags;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Refusals;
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

class MessageCacheTest extends FunctionalTest {

  private StartedConversation conversation;
  private String message;

  @BeforeEach
  void sendAMessage() {
    conversation = StartedConversation.start(http, contract);
    message = conversation.send(http, contract, "Je passe samedi.");
  }

  @AfterEach
  void deleteTheListing() {
    conversation.deleteTheListing(http);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
  void givesAStrongTagToTheAcceptedJsonType(String accept) {
    Http.Response answer = read(accept);

    assertThat(answer.code()).isEqualTo(200);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.parseMediaType(accept)))
        .isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(answer.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(answer.header(HttpHeaders.ETAG)).matches(EntityTags.STRONG);
    assertThat(answer.headerValues(HttpHeaders.LINK))
        .singleElement()
        .satisfies(link ->
            assertThat(link)
                .contains("<" + message + ">", "rel=\"alternate\"", "type=\"text/html\""));
    assertThat(answer.body()).contains("\"text\":\"Je passe samedi.\"");
  }

  @Test
  void givesAWeakTagToThePage() {
    Http.Response page = read(BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(page.header(HttpHeaders.ETAG)).startsWith("W/\"");
    assertThat(page.body()).contains("Je passe samedi.");
  }

  /** A message never changes, and its representation says nothing about the other messages. */
  @ParameterizedTest
  @ValueSource(strings = {MediaTypes.HAL_JSON_VALUE, BROWSER_ACCEPT})
  void keepsItsTagWhenAnotherMessageIsSent(String accept) {
    Http.Response before = read(accept);

    conversation.send(http, contract, "Plutôt dimanche.");

    Http.Response after = read(accept);
    assertThat(after.code()).isEqualTo(200);
    assertThat(after.header(HttpHeaders.ETAG)).isEqualTo(before.header(HttpHeaders.ETAG));
    assertThat(after.body()).isEqualTo(before.body());
  }

  /** RFC 9110, section 15.4.5: a 304 carries the headers that a 200 would have sent. */
  @ParameterizedTest
  @ValueSource(strings = {MediaTypes.HAL_JSON_VALUE, BROWSER_ACCEPT})
  @Req("H-08")
  void returns304WithTheHeadersOfTheOkWhenTagIsCurrent(String accept) {
    Http.Response ok = read(accept);

    Http.Response notModified =
        http.get(
            message,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.AUTHORIZATION,
            conversation.taker().account().basic(),
            HttpHeaders.IF_NONE_MATCH,
            ok.header(HttpHeaders.ETAG));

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

  /** No representation of a message holds a template, so there is no HAL-FORMS to give. */
  @Test
  @Req("H-05")
  void returns406WhenTheClientAcceptsOnlyHalForms() {
    Http.Response refused = read(MediaTypes.HAL_FORMS_JSON_VALUE);

    Refusals.assertRefused(refused, MediaType.APPLICATION_JSON_VALUE, 406, "Non acceptable");
    Alternates.assertTheAlternates(
        message,
        refused.headerValues(HttpHeaders.LINK),
        List.of(
            MediaType.TEXT_HTML_VALUE,
            MediaTypes.HAL_JSON_VALUE,
            MediaType.APPLICATION_JSON_VALUE));
  }

  private Http.Response read(String accept) {
    return conversation.read(http, message, accept);
  }
}
