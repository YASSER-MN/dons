package fr.uca.dons.messaging.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.AllowHeader;
import fr.uca.dons.support.ConversationForms;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Refusals;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.StartedConversation;
import fr.uca.dons.support.TestConversations;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestUsers;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

class MessageCreateFormRefusalTest extends FunctionalTest {

  private static final String GET = "GET";
  private static final String POST = "POST";

  private StartedConversation conversation;
  private String form;

  @BeforeEach
  void startAConversation() {
    conversation = StartedConversation.start(http, contract);
    form = contract.path("message-create-form", conversation.id());
  }

  @AfterEach
  void deleteTheListing() {
    conversation.deleteTheListing(http);
  }

  @ParameterizedTest
  @ValueSource(strings = {GET, POST})
  @Req({"F-12", "S-05", "H-11", "H-12"})
  void returns404ForAThirdUser(String method) {
    Http.Response refused = request(method, form, aThirdUser());

    assertThatItIsNotFound(refused);
  }

  /** Only the validation refuses a blank text: a 404 shows that the check of the user hides it. */
  @Test
  @Req({"F-12", "S-05", "H-11", "H-12"})
  void returns404WhenAThirdUserSendsABlankText() {
    Http.Response refused = submit(form, aThirdUser(), BROWSER_ACCEPT, " ");

    assertThatItIsNotFound(refused);
  }

  @ParameterizedTest
  @ValueSource(strings = {GET, POST})
  @Req("H-11")
  void returns404WhenTheConversationIsUnknown(String method) {
    String unknown = contract.path("message-create-form", TestListings.NO_SUCH_ID);

    Http.Response refused = request(method, unknown, conversation.donor().account());

    assertThatItIsNotFound(refused);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("S-02")
  void returns403AndSendsNothingWhenTheFormCarriesNoToken(String accept) {
    Http.Response refused =
        http.send(
            HttpMethod.POST,
            form,
            TestUsers.fields("text", "Bonjour"),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.COOKIE,
            TestUsers.authCookie(TestUsers.login(http, contract, conversation.donor().account())));

    Refusals.assertRefused(refused, accept, 403, "Interdit");
    assertThatNothingWasSent(refused);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("H-06")
  void returns415AndSendsNothingWhenTheBodyIsJson(String accept) {
    Http.Response refused =
        sendAsTheDonor(
            HttpMethod.POST,
            TestConversations.bodyOfAMessage("Bonjour"),
            MediaType.APPLICATION_JSON_VALUE,
            accept);

    Refusals.assertRefused(refused, accept, 415, "Type de média non pris en charge");
    assertThat(refused.headerValues(HttpHeaders.ACCEPT))
        .containsExactly(MediaType.APPLICATION_FORM_URLENCODED_VALUE);
    assertThatNothingWasSent(refused);
  }

  @Test
  @Req("H-05")
  void returns406AndSendsNothingWhenTheFormIsSentForJson() {
    Http.Response refused =
        submit(form, conversation.donor().account(), MediaType.APPLICATION_JSON_VALUE, "Bonjour");

    Refusals.assertRefused(refused, MediaType.APPLICATION_JSON_VALUE, 406, "Non acceptable");
    assertThat(refused.headerValues(HttpHeaders.LINK))
        .singleElement()
        .asString()
        .contains("rel=\"alternate\"", "type=\"text/html\"");
    assertThatNothingWasSent(refused);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("H-04")
  void returns405WhenTheFormIsReplaced(String accept) {
    Http.Response refused =
        sendAsTheDonor(
            HttpMethod.PUT,
            TestUsers.fields("text", "Bonjour"),
            MediaType.APPLICATION_FORM_URLENCODED_VALUE,
            accept);

    Refusals.assertRefused(refused, accept, 405, "Méthode non autorisée");
    assertThat(AllowHeader.of(refused)).containsExactlyInAnyOrder("GET", "HEAD", "POST", "OPTIONS");
    assertThatNothingWasSent(refused);
  }

  @Test
  @Req("H-12")
  void returns401ToAnAnonymousApiClientThatReadsTheForm() {
    Http.Response refused = http.get(form, HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);

    Refusals.assertChallenged(refused, MediaType.APPLICATION_JSON_VALUE);
  }

  @Test
  @Req("H-12")
  void leadsAnAnonymousBrowserToTheLoginAndBackToTheForm() {
    Http.Response answer = http.get(form, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    Refusals.assertLeadsToTheLogin(answer, http.url(contract.path("login")), form);
  }

  @Test
  @Req("H-12")
  void returns401ToAnAnonymousApiClientThatSendsTheForm() {
    Http.Response refused =
        ConversationForms.submitAnonymously(http, contract, form, MediaType.APPLICATION_JSON_VALUE);

    Refusals.assertChallenged(refused, MediaType.APPLICATION_JSON_VALUE);
    assertThatNothingWasSent(refused);
  }

  @Test
  @Req("H-12")
  void leadsAnAnonymousBrowserThatSendsTheFormToTheLoginAndBack() {
    Http.Response answer =
        ConversationForms.submitAnonymously(http, contract, form, BROWSER_ACCEPT);

    Refusals.assertLeadsToTheLogin(answer, http.url(contract.path("login")), form);
    conversation.assertThatOnlyTheFirstMessageExists(http, contract);
  }

  private void assertThatItIsNotFound(Http.Response refused) {
    Refusals.assertRefused(refused, BROWSER_ACCEPT, 404, "Non trouvé");
    assertThat(refused.body()).doesNotContain("<form", "Exception");
    assertThatNothingWasSent(refused);
  }

  private void assertThatNothingWasSent(Http.Response refused) {
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    conversation.assertThatOnlyTheFirstMessageExists(http, contract);
  }

  private TestUsers.Account aThirdUser() {
    return TestUsers.register(http, contract, "replythird").account();
  }

  private Http.Response request(String method, String target, TestUsers.Account user) {
    return switch (method) {
      case GET -> ConversationForms.open(http, target, user, BROWSER_ACCEPT);
      case POST -> submit(target, user, BROWSER_ACCEPT, "Bonjour");
      default -> throw new IllegalArgumentException(method);
    };
  }

  private Http.Response submit(String target, TestUsers.Account user, String accept, String text) {
    return ConversationForms.submit(http, contract, target, user, accept, text);
  }

  private Http.Response sendAsTheDonor(
      HttpMethod method, String body, String contentType, String accept) {
    return http.send(
        method,
        form,
        body,
        HttpHeaders.CONTENT_TYPE,
        contentType,
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.AUTHORIZATION,
        conversation.donor().account().basic());
  }
}
