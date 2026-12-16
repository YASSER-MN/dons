package fr.uca.dons.messaging.web;

import static fr.uca.dons.support.Refusals.assertRefused;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.StartedConversation;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponents;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * The conversation holds 21 messages, one more than a page of 20. The API cannot choose an instant:
 * the repository test covers messages of the same instant.
 */
class MessagesPagingTest extends FunctionalTest {

  private static final int ANSWERS = 20;

  private final List<String> texts = new ArrayList<>();
  private StartedConversation conversation;
  private String messages;

  @BeforeEach
  void sendTwentyOneMessages() {
    conversation = StartedConversation.start(http, contract);
    messages = contract.path("messages", conversation.id());
    texts.add(StartedConversation.FIRST_TEXT);
    for (int number = 1; number <= ANSWERS; number++) {
      String text = "Message " + number;
      conversation.send(http, contract, text);
      texts.add(text);
    }
  }

  @AfterEach
  void deleteTheListing() {
    conversation.deleteTheListing(http);
  }

  @Test
  @Req("H-15")
  void followsNextAndPreviousLinks() {
    Http.Response first = readAsHal(messages);
    assertThat(first.code()).isEqualTo(200);
    assertThat(textsOf(first)).isEqualTo(texts.reversed().subList(0, 20));
    assertThat(linksOf(first)).containsKey("next").doesNotContainKey("prev");
    String next = JsonPath.read(first.body(), "$._links.next.href");
    assertThatItPages(next, "after");

    Http.Response second = readAsHal(next);

    assertThat(second.code()).isEqualTo(200);
    assertThat(second.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(second.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(second.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(textsOf(second)).containsExactly(StartedConversation.FIRST_TEXT);
    assertThat(linksOf(second)).containsKey("prev").doesNotContainKey("next");
    assertThat(JsonPath.<String>read(second.body(), "$._links.self.href")).isEqualTo(next);
    String prev = JsonPath.read(second.body(), "$._links.prev.href");
    assertThatItPages(prev, "before");
    Http.Response back = readAsHal(prev);
    assertThat(back.code()).isEqualTo(200);
    assertThat(textsOf(back)).isEqualTo(texts.reversed().subList(0, 20));
    assertThat(linksOf(back)).containsKey("next").doesNotContainKey("prev");
  }

  /** The target of a template is its self link when it names none, and that is page 2 here. */
  @Test
  void sendsFromTheSecondPageToTheList() {
    String next = JsonPath.read(readAsHal(messages).body(), "$._links.next.href");

    Http.Response second = conversation.read(http, next, MediaTypes.HAL_FORMS_JSON_VALUE);

    assertThat(second.code()).isEqualTo(200);
    assertThat(second.contentType().equalsTypeAndSubtype(MediaTypes.HAL_FORMS_JSON)).isTrue();
    assertThat(JsonPath.<String>read(second.body(), "$._templates.default.method"))
        .isEqualTo("POST");
    assertThat(JsonPath.<String>read(second.body(), "$._templates.default.target"))
        .isEqualTo(http.url(messages));
  }

  @ParameterizedTest(name = "{0} {1}")
  @MethodSource("forgedCursorQueries")
  @Req({"H-13", "H-15"})
  void returns400WhenCursorIsForged(String query, String accept) {
    String path = UriComponentsBuilder.fromPath(messages).query(query).encode().toUriString();

    assertRefused(conversation.read(http, path, accept), accept, 400, "Requête incorrecte");
  }

  /** The Base64 text of "x y" decodes, but holds no instant. */
  static Stream<Arguments> forgedCursorQueries() {
    return Stream.of(MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT)
        .flatMap(accept ->
            Stream.of(Arguments.of("after=%%%", accept), Arguments.of("after=eCB5", accept)));
  }

  /** Each token is one that the application wrote, so only their pair is refused. */
  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"H-13", "H-15"})
  void returns400WhenQueryHasBothCursors(String accept) {
    String next = JsonPath.read(readAsHal(messages).body(), "$._links.next.href");
    String token =
        UriComponentsBuilder.fromUriString(next).build().getQueryParams().getFirst("after");
    String both =
        UriComponentsBuilder.fromPath(messages)
            .queryParam("after", token)
            .queryParam("before", token)
            .toUriString();

    assertRefused(conversation.read(http, both, accept), accept, 400, "Requête incorrecte");
  }

  private void assertThatItPages(String url, String parameter) {
    UriComponents link = UriComponentsBuilder.fromUriString(url).build();
    assertThat(link.getPath()).isEqualTo(messages);
    assertThat(link.getQueryParams()).containsOnlyKeys(parameter);
    assertThat(link.getQueryParams().getFirst(parameter)).matches("[A-Za-z0-9_-]+");
  }

  private static List<String> textsOf(Http.Response page) {
    return JsonPath.read(page.body(), "$._embedded.item[*].text");
  }

  private static Map<String, Object> linksOf(Http.Response page) {
    return JsonPath.read(page.body(), "$._links");
  }

  private Http.Response readAsHal(String path) {
    return conversation.read(http, path, MediaTypes.HAL_JSON_VALUE);
  }
}
