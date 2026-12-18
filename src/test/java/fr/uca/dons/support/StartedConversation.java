package fr.uca.dons.support;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;

/**
 * A conversation between two users registered for one test, about a listing published for it. The
 * test may write in it, and deletes the listing at its end.
 */
public record StartedConversation(
    TestUsers.Registered donor,
    TestUsers.Registered taker,
    String id,
    PublishedListings published) {

  public static final String FIRST_TEXT = "Toujours disponible ?";

  public static StartedConversation start(Http http, Contract contract) {
    TestUsers.Registered donor = TestUsers.register(http, contract, "talkingdonor");
    TestUsers.Registered taker = TestUsers.register(http, contract, "talkingtaker");
    return startAbout("Chaises", http, contract, donor, taker, new PublishedListings());
  }

  /** Another conversation of the same users. {@link #deleteTheListing} of either ends both. */
  public StartedConversation startAnother(Http http, Contract contract) {
    return startAbout("Table", http, contract, donor, taker, published);
  }

  private static StartedConversation startAbout(
      String title,
      Http http,
      Contract contract,
      TestUsers.Registered donor,
      TestUsers.Registered taker,
      PublishedListings published) {
    String listing =
        published.publish(http, contract, donor.account(), TestLots.listingTitled(title));
    String location =
        TestConversations.start(
            http,
            contract,
            taker.account(),
            TestConversations.bodyAboutListing(Urls.lastSegment(listing), FIRST_TEXT));
    return new StartedConversation(donor, taker, Urls.lastSegment(location), published);
  }

  /** Sends a message of the taker and returns its URL. */
  public String send(Http http, Contract contract, String text) {
    return TestConversations.send(http, contract, taker.account(), id, text);
  }

  /** Reads a URL or a path as the taker. */
  public Http.Response read(Http http, String path, String accept) {
    return http.get(
        path, HttpHeaders.ACCEPT, accept, HttpHeaders.AUTHORIZATION, taker.account().basic());
  }

  /** The texts of the first page of messages, the newest first. */
  public List<String> texts(Http http, Contract contract) {
    Http.Response page = read(http, contract.path("messages", id), MediaTypes.HAL_JSON_VALUE);
    assertThat(page.code()).isEqualTo(200);
    return JsonPath.read(page.body(), "$._embedded.item[*].text");
  }

  public void assertThatOnlyTheFirstMessageExists(Http http, Contract contract) {
    assertThat(texts(http, contract)).containsExactly(FIRST_TEXT);
  }

  public void deleteTheListing(Http http) {
    published.deleteAll(http, donor.account());
  }
}
