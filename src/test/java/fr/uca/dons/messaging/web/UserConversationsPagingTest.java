package fr.uca.dons.messaging.web;

import static fr.uca.dons.support.Refusals.assertRefused;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.PublishedListings;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestConversations;
import fr.uca.dons.support.TestLots;
import fr.uca.dons.support.TestUsers;
import fr.uca.dons.support.Urls;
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
 * Two users registered for each test have 21 conversations, one more than a page of 20, so no other
 * test reads them. The API cannot choose an instant: the repository test covers conversations of
 * the same instant.
 */
class UserConversationsPagingTest extends FunctionalTest {

  private static final int CONVERSATIONS = 21;

  private final PublishedListings published = new PublishedListings();
  private final List<String> conversations = new ArrayList<>();
  private TestUsers.Registered donor;
  private TestUsers.Registered taker;

  @BeforeEach
  void startTwentyOneConversations() {
    donor = TestUsers.register(http, contract, "pagingdonor");
    taker = TestUsers.register(http, contract, "pagingtaker");
    for (int number = 1; number <= CONVERSATIONS; number++) {
      String listing =
          published.publish(http, contract, donor.account(), TestLots.listingTitled("Assiettes"));
      conversations.add(
          TestConversations.start(
              http,
              contract,
              taker.account(),
              TestConversations.bodyAboutListing(Urls.lastSegment(listing), "Bonjour")));
    }
  }

  @AfterEach
  void deleteTheListings() {
    published.deleteAll(http, donor.account());
  }

  @Test
  @Req("H-15")
  void followsNextAndPreviousLinks() {
    String path = contract.path("user-conversations", taker.id());
    Http.Response first = readAsHal(path);
    assertThat(first.code()).isEqualTo(200);
    assertThat(selves(first)).isEqualTo(conversations.reversed().subList(0, 20));
    assertThat(JsonPath.<Map<String, Object>>read(first.body(), "$._links"))
        .containsKey("next")
        .doesNotContainKey("prev");
    String next = JsonPath.read(first.body(), "$._links.next.href");
    UriComponents nextLink = UriComponentsBuilder.fromUriString(next).build();
    assertThat(nextLink.getPath()).isEqualTo(path);
    assertThat(nextLink.getQueryParams()).containsOnlyKeys("after");
    assertThat(nextLink.getQueryParams().getFirst("after")).matches("[A-Za-z0-9_-]+");

    Http.Response second = readAsHal(next);

    assertThat(second.code()).isEqualTo(200);
    assertThat(second.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(second.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(second.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(selves(second)).containsExactly(conversations.getFirst());
    assertThat(JsonPath.<Map<String, Object>>read(second.body(), "$._links"))
        .containsKey("prev")
        .doesNotContainKey("next");
    assertThat(JsonPath.<String>read(second.body(), "$._links.self.href")).isEqualTo(next);
    String prev = JsonPath.read(second.body(), "$._links.prev.href");
    UriComponents prevLink = UriComponentsBuilder.fromUriString(prev).build();
    assertThat(prevLink.getPath()).isEqualTo(path);
    assertThat(prevLink.getQueryParams()).containsOnlyKeys("before");
    Http.Response back = readAsHal(prev);
    assertThat(back.code()).isEqualTo(200);
    assertThat(selves(back)).isEqualTo(conversations.reversed().subList(0, 20));
    assertThat(JsonPath.<Map<String, Object>>read(back.body(), "$._links"))
        .containsKey("next")
        .doesNotContainKey("prev");
  }

  @ParameterizedTest(name = "{0} {1}")
  @MethodSource("forgedCursorQueries")
  @Req({"H-13", "H-15"})
  void returns400WhenCursorIsForged(String query, String accept) {
    String path =
        UriComponentsBuilder.fromPath(contract.path("user-conversations", taker.id()))
            .query(query)
            .encode()
            .toUriString();

    assertRefused(read(path, accept), accept, 400, "Requête incorrecte");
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
    String path = contract.path("user-conversations", taker.id());
    String next = JsonPath.read(readAsHal(path).body(), "$._links.next.href");
    String token =
        UriComponentsBuilder.fromUriString(next).build().getQueryParams().getFirst("after");
    String both =
        UriComponentsBuilder.fromPath(path)
            .queryParam("after", token)
            .queryParam("before", token)
            .toUriString();

    assertRefused(read(both, accept), accept, 400, "Requête incorrecte");
  }

  private static List<String> selves(Http.Response page) {
    return JsonPath.read(page.body(), "$._embedded.item[*]._links.self.href");
  }

  private Http.Response readAsHal(String path) {
    return read(path, MediaTypes.HAL_JSON_VALUE);
  }

  private Http.Response read(String path, String accept) {
    return http.get(
        path, HttpHeaders.ACCEPT, accept, HttpHeaders.AUTHORIZATION, taker.account().basic());
  }
}
