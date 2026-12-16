package fr.uca.dons.support;

import static org.assertj.core.api.Assertions.assertThat;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

/** The conversations of db/testdata, which no test writes. Camille and dominique have both. */
public final class TestConversations {

  /**
   * Camille writes to dominique about {@link TestListings#MARKUP_ID}. The newest one of
   * db/testdata, with three messages.
   */
  public static final String ABOUT_A_LISTING_ID = "2b7d9f1a-6c3e-4a5b-9d8f-1e0c4b6a5d01";

  /** Camille, the donor, wrote first about {@link TestLots#DOMINIQUE_REQUEST_ID}. */
  public static final String ABOUT_A_REQUEST_ID = "2b7d9f1a-6c3e-4a5b-9d8f-1e0c4b6a5d02";

  /** The message of camille that starts {@link #ABOUT_A_LISTING_ID}. */
  public static final String FIRST_MESSAGE_ID = "4f8a2c6e-0b1d-4e3f-8a7c-9d5b3f1e7a01";

  /** An answer of dominique, with markup in its text. */
  public static final String MARKUP_MESSAGE_ID = "4f8a2c6e-0b1d-4e3f-8a7c-9d5b3f1e7a02";

  /** Another answer of dominique, at the same instant as {@link #MARKUP_MESSAGE_ID}. */
  public static final String LAST_MESSAGE_ID = "4f8a2c6e-0b1d-4e3f-8a7c-9d5b3f1e7a03";

  /** The only message of {@link #ABOUT_A_REQUEST_ID}. */
  public static final String REQUEST_MESSAGE_ID = "4f8a2c6e-0b1d-4e3f-8a7c-9d5b3f1e7a04";

  private TestConversations() {}

  public static String bodyAboutListing(String listingId, String text) {
    return "{\"listing\": \"%s\", \"text\": \"%s\"}".formatted(listingId, text);
  }

  public static String bodyAboutLot(String lotId, String text) {
    return "{\"lot\": \"%s\", \"text\": \"%s\"}".formatted(lotId, text);
  }

  public static String bodyOfAMessage(String text) {
    return "{\"text\": \"%s\"}".formatted(text);
  }

  /** Starts a conversation with one of the bodies above and returns its URL. */
  public static String start(Http http, Contract contract, TestUsers.Account writer, String body) {
    Http.Response created =
        http.send(
            HttpMethod.POST,
            contract.path("conversations"),
            body,
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            writer.basic());
    assertThat(created.code()).as("the start of the conversation").isEqualTo(201);
    return created.header(HttpHeaders.LOCATION);
  }

  /** Sends a message in the conversation and returns its URL. */
  public static String send(
      Http http, Contract contract, TestUsers.Account writer, String conversationId, String text) {
    Http.Response sent =
        http.send(
            HttpMethod.POST,
            contract.path("messages", conversationId),
            bodyOfAMessage(text),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            writer.basic());
    assertThat(sent.code()).as("the message").isEqualTo(201);
    return sent.header(HttpHeaders.LOCATION);
  }
}
