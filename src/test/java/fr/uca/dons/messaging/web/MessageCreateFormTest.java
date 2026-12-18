package fr.uca.dons.messaging.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.MessagingRequests;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.StartedConversation;
import fr.uca.dons.support.TestUsers;
import fr.uca.dons.support.Urls;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class MessageCreateFormTest extends FunctionalTest {

  private static final Pattern MESSAGE_ID_FIELD =
      Pattern.compile(
          "<input type=\"hidden\" name=\"messageId\""
              + " value=\"([0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12})\">");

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

  @Test
  @Req("F-12")
  void showsTheForm() {
    Http.Response page = open(conversation.donor());

    assertThatItIsTheFormTo(conversation.taker(), page);
  }

  @Test
  @Req("F-12")
  void namesTheDonorToTheTaker() {
    Http.Response page = open(conversation.taker());

    assertThatItIsTheFormTo(conversation.donor(), page);
  }

  @Test
  @Req({"F-12", "H-02", "H-03"})
  void returns303ToTheNewMessage() {
    Http.Response answer = submit("Oui, passez <samedi>.");

    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.headerValues(HttpHeaders.LOCATION)).hasSize(1);
    String location = answer.header(HttpHeaders.LOCATION);
    assertThat(location)
        .isEqualTo(
            http.url(contract.path("message", conversation.id(), Urls.lastSegment(location))));
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.body()).isEmpty();
    String messages = messages();
    assertThat(JsonPath.<List<String>>read(messages, "$._embedded.item[*].text"))
        .containsExactly("Oui, passez <samedi>.", StartedConversation.FIRST_TEXT);
    assertThat(JsonPath.<String>read(messages, "$._embedded.item[0]._links.self.href"))
        .isEqualTo(location);
    assertThat(JsonPath.<String>read(messages, "$._embedded.item[0]._links.author.href"))
        .isEqualTo(http.url(contract.path("user", conversation.donor().id())));
  }

  @Test
  void countsALineBreakOfABrowserAsOneCharacter() {
    Http.Response answer = submit("Oui,\r\n" + "m".repeat(3995));

    assertThat(answer.code()).isEqualTo(303);
    assertThat(JsonPath.<List<String>>read(messages(), "$._embedded.item[*].text"))
        .containsExactly("Oui,\n" + "m".repeat(3995), StartedConversation.FIRST_TEXT);
  }

  @Test
  @Req("H-03")
  void returns422WithTheFormWhenTheTextIsTooLong() {
    Http.Response answer = submit("<b>" + "m".repeat(3998));

    assertThatItShowsTheError(
        answer, "Le message compte au plus 4000 caractères.", "&lt;b&gt;" + "m".repeat(3998));
  }

  @Test
  @Req("H-03")
  void returns422WithTheFormWhenTheTextIsBlank() {
    Http.Response answer = submit(" \n ");

    assertThatItShowsTheError(answer, "Le message est obligatoire.", "");
  }

  @Test
  void keepsTheIdOfTheMessageWhenTheTextIsRefused() {
    String messageId = messageIdOf(open(conversation.donor()));

    Http.Response answer =
        MessagingRequests.submitReply(
            http, contract, form, conversation.donor().account(), messageId, " ");

    assertThatItShowsTheError(answer, "Le message est obligatoire.", "");
    assertThat(messageIdOf(answer)).isEqualTo(messageId);
  }

  @Test
  void givesEachOpenedFormItsOwnMessageId() {
    String first = messageIdOf(open(conversation.donor()));

    String second = messageIdOf(open(conversation.donor()));

    assertThat(second).isNotEqualTo(first);
  }

  private void assertThatItIsTheFormTo(TestUsers.Registered recipient, Http.Response page) {
    assertThatItIsAPage(page, 200);
    assertThatItHoldsTheForm(page, recipient, "");
    assertThat(page.body()).doesNotContain("role=\"alert\"");
  }

  /** The message stands directly before the label of the field that it is about. */
  private void assertThatItShowsTheError(Http.Response answer, String message, String text) {
    assertThatItIsAPage(answer, 422);
    assertThat(answer.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThatItHoldsTheForm(answer, conversation.taker(), text);
    assertThat(answer.body())
        .contains(
            "<ul role=\"alert\">\n<li>" + message + "</li>\n</ul>\n<p>\n<label for=\"text\">");
    conversation.assertThatOnlyTheFirstMessageExists(http, contract);
  }

  private static void assertThatItIsAPage(Http.Response page, int status) {
    assertThat(page.code()).isEqualTo(status);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(page.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(page.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(page.body())
        .contains("<html lang=\"fr\">", "<h1>Écrire un message</h1>")
        .containsOnlyOnce("<h1>");
  }

  private void assertThatItHoldsTheForm(
      Http.Response page, TestUsers.Registered recipient, String text) {
    assertThat(page.body())
        .contains(
            "<dt>Destinataire</dt><dd>" + recipient.account().username() + "</dd>",
            "<form method=\"post\" action=\"" + http.url(form) + "\">",
            "<label for=\"text\">Votre message</label>\n"
                + "<textarea id=\"text\" name=\"text\" maxlength=\"4000\" required>"
                + text
                + "</textarea>",
            "<button type=\"submit\">Envoyer le message</button>",
            "<a rel=\"up\" href=\""
                + http.url(contract.path("conversation", conversation.id()))
                + "\">Voir la conversation</a>");
    assertThat(TestUsers.CSRF_FIELD.matcher(page.body()).find())
        .as("the hidden CSRF field")
        .isTrue();
    assertThat(messageIdOf(page)).isNotEmpty();
  }

  private static String messageIdOf(Http.Response page) {
    Matcher field = MESSAGE_ID_FIELD.matcher(page.body());
    assertThat(field.find()).as("the hidden field with the id of the message").isTrue();
    return field.group(1);
  }

  private String messages() {
    Http.Response page =
        conversation.read(
            http, contract.path("messages", conversation.id()), MediaTypes.HAL_JSON_VALUE);
    assertThat(page.code()).isEqualTo(200);
    return page.body();
  }

  private Http.Response open(TestUsers.Registered reader) {
    return MessagingRequests.open(http, form, reader.account(), BROWSER_ACCEPT);
  }

  /** The donor answers the first message, which the taker wrote. */
  private Http.Response submit(String text) {
    return MessagingRequests.submit(
        http, contract, form, conversation.donor().account(), BROWSER_ACCEPT, text);
  }
}
