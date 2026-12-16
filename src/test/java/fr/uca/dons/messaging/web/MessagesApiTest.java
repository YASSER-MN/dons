package fr.uca.dons.messaging.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.EntityTags;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Refusals;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestConversations;
import fr.uca.dons.support.TestUsers;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class MessagesApiTest extends FunctionalTest {

  /** The two answers of dominique share one instant: the greater id comes first. */
  @Test
  @Req("F-12")
  void listsTheMessagesNewestFirst() {
    Http.Response page = read(TestUsers.CAMILLE, MediaTypes.HAL_JSON_VALUE);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(page.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(page.header(HttpHeaders.ETAG)).matches(EntityTags.STRONG);
    assertThat(JsonPath.<String>read(page.body(), "$._links.self.href"))
        .isEqualTo(http.url(contract.path("messages", TestConversations.ABOUT_A_LISTING_ID)));
    assertThat(JsonPath.<List<String>>read(page.body(), "$._embedded.item[*]._links.self.href"))
        .containsExactly(
            urlOf(TestConversations.LAST_MESSAGE_ID),
            urlOf(TestConversations.MARKUP_MESSAGE_ID),
            urlOf(TestConversations.FIRST_MESSAGE_ID));
    assertThat(JsonPath.<List<String>>read(page.body(), "$._embedded.item[*].text"))
        .containsExactly(
            "Passez samedi à 10 h.",
            "Oui, elle est <b>disponible</b>.",
            "Bonjour, la table est-elle encore disponible ?");
  }

  static Stream<TestUsers.Account> participants() {
    return Stream.of(TestUsers.CAMILLE, TestUsers.DOMINIQUE);
  }

  @ParameterizedTest
  @MethodSource("participants")
  void offersTheTemplateThatSendsAMessage(TestUsers.Account participant) {
    Http.Response page = read(participant, MediaTypes.HAL_FORMS_JSON_VALUE);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaTypes.HAL_FORMS_JSON)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(page.header(HttpHeaders.ETAG)).matches(EntityTags.STRONG);
    assertThat(JsonPath.<Map<String, Object>>read(page.body(), "$._templates"))
        .containsOnlyKeys("default");
    assertThat(JsonPath.<String>read(page.body(), "$._templates.default.method")).isEqualTo("POST");
    assertThat(JsonPath.<String>read(page.body(), "$._templates.default.contentType"))
        .isEqualTo(MediaType.APPLICATION_JSON_VALUE);
    assertThat(JsonPath.<List<String>>read(page.body(), "$._templates.default.properties[*].name"))
        .containsExactly("text");
    assertThat(JsonPath.<Boolean>read(page.body(), "$._templates.default.properties[0].required"))
        .isTrue();
    assertThat(JsonPath.<String>read(page.body(), "$._templates.default.properties[0].prompt"))
        .isEqualTo("Message");
  }

  /** The body tells a third user nothing that the body of an unknown id does not tell. */
  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"F-12", "H-11", "H-12"})
  void returns404ForAThirdUser(String accept) {
    TestUsers.Account stranger = TestUsers.register(http, contract, "stranger").account();
    String unknownId = UUID.randomUUID().toString();

    Http.Response refused = read(stranger, accept);

    Refusals.assertRefused(refused, accept, 404, "Non trouvé");
    assertThat(refused.body().replace(TestConversations.ABOUT_A_LISTING_ID, unknownId))
        .isEqualTo(
            http.get(
                    contract.path("messages", unknownId),
                    HttpHeaders.ACCEPT,
                    accept,
                    HttpHeaders.AUTHORIZATION,
                    stranger.basic())
                .body());
  }

  @Test
  @Req("H-12")
  void returns401ToAnAnonymousApiClient() {
    Http.Response refused =
        http.get(
            contract.path("messages", TestConversations.ABOUT_A_LISTING_ID),
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE);

    Refusals.assertChallenged(refused, MediaType.APPLICATION_JSON_VALUE);
  }

  @Test
  @Req("H-12")
  void leadsAnAnonymousBrowserToTheLogin() {
    String path = contract.path("messages", TestConversations.ABOUT_A_LISTING_ID);

    Http.Response answer = http.get(path, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    Refusals.assertLeadsToTheLogin(answer, http.url(contract.path("login")), path);
  }

  private String urlOf(String messageId) {
    return http.url(contract.path("message", TestConversations.ABOUT_A_LISTING_ID, messageId));
  }

  private Http.Response read(TestUsers.Account reader, String accept) {
    return http.get(
        contract.path("messages", TestConversations.ABOUT_A_LISTING_ID),
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.AUTHORIZATION,
        reader.basic());
  }
}
