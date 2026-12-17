package fr.uca.dons.support;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponents;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * The form that starts a conversation and the form that answers it, as a user sends them, and the
 * read of the list of conversations of a user.
 */
public final class MessagingRequests {

  private MessagingRequests() {}

  /** The form about one subject. The parameter is {@code listing} or {@code lot}. */
  public static String formAbout(Contract contract, String parameter, String subjectId) {
    return UriComponentsBuilder.fromUriString(contract.path("conversation-create-form"))
        .queryParam(parameter, subjectId)
        .build()
        .toUriString();
  }

  /** The URL of the form as a page writes it: JMustache escapes {@code =} in an attribute. */
  public static String hrefOf(Http http, String form) {
    UriComponents parts = UriComponentsBuilder.fromUriString(form).build();
    return UriComponentsBuilder.fromUriString(http.url(parts.getPath()))
        .query(parts.getQuery())
        .build()
        .toUriString()
        .replace("=", "&#x3D;");
  }

  public static Http.Response open(
      Http http, String form, TestUsers.Account reader, String accept) {
    return http.get(form, HttpHeaders.ACCEPT, accept, HttpHeaders.AUTHORIZATION, reader.basic());
  }

  /**
   * Sends the form as a browser does, with a cookie and a token. They come from the login page,
   * because the form itself is refused in some of the states under test.
   */
  public static Http.Response submit(
      Http http,
      Contract contract,
      String form,
      TestUsers.Account writer,
      String accept,
      String text) {
    return submitFields(http, contract, form, writer, accept, TestUsers.fields("text", text));
  }

  /** Sends the form that answers a conversation, with the id that its hidden field holds. */
  public static Http.Response submitReply(
      Http http,
      Contract contract,
      String form,
      TestUsers.Account writer,
      String messageId,
      String text) {
    return submitFields(
        http,
        contract,
        form,
        writer,
        FunctionalTest.BROWSER_ACCEPT,
        TestUsers.fields("messageId", messageId, "text", text));
  }

  private static Http.Response submitFields(
      Http http,
      Contract contract,
      String form,
      TestUsers.Account writer,
      String accept,
      String fields) {
    String authCookie = TestUsers.authCookie(TestUsers.login(http, contract, writer));
    TestUsers.OpenForm open = TestUsers.openLoginForm(http, contract);
    return http.send(
        HttpMethod.POST,
        form,
        TestUsers.fields("_csrf", open.token()) + "&" + fields,
        HttpHeaders.CONTENT_TYPE,
        MediaType.APPLICATION_FORM_URLENCODED_VALUE,
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.COOKIE,
        authCookie + "; " + open.cookie());
  }

  /** The token is valid, so only the missing credentials refuse the form. */
  public static Http.Response submitAnonymously(
      Http http, Contract contract, String form, String accept) {
    TestUsers.OpenForm open = TestUsers.openLoginForm(http, contract);
    return http.send(
        HttpMethod.POST,
        form,
        TestUsers.fields("_csrf", open.token(), "text", "Bonjour"),
        HttpHeaders.CONTENT_TYPE,
        MediaType.APPLICATION_FORM_URLENCODED_VALUE,
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.COOKIE,
        open.cookie());
  }

  /** The URLs of the conversations of a user. HAL leaves out an empty {@code _embedded}. */
  public static List<String> conversationsOf(
      Http http, Contract contract, TestUsers.Registered user) {
    Http.Response list =
        http.get(
            contract.path("user-conversations", user.id()),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            user.account().basic());
    assertThat(list.code()).isEqualTo(200);
    return JsonPath.read(list.body(), "$..item[*]._links.self.href");
  }
}
