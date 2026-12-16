package fr.uca.dons.social.web;

import static fr.uca.dons.support.Refusals.assertRefused;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.PublishedListings;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestLots;
import fr.uca.dons.support.TestUsers;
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
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponents;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * A user registered for each test creates 21 lots, one more than a page of 20, so no other test
 * reads them. The API cannot choose an instant: the repository test covers two lots of the same
 * instant.
 */
class LotsPagingTest extends FunctionalTest {

  private static final int LOTS = 21;

  private final PublishedListings published = new PublishedListings();
  private final List<String> lots = new ArrayList<>();
  private TestUsers.Registered owner;

  @BeforeEach
  void createTwentyOneLots() {
    owner = TestUsers.register(http, contract, "paging");
    String listing =
        published.publish(http, contract, owner.account(), TestLots.listingTitled("Assiettes"));
    for (int number = 1; number <= LOTS; number++) {
      lots.add(create(listing));
    }
  }

  @AfterEach
  void deletePublishedListing() {
    published.deleteAll(http, owner.account());
  }

  @Test
  @Req("H-15")
  void followsNextAndPreviousLinks() {
    String path = contract.path("lots", owner.id());
    Http.Response first = readAsHal(path);
    assertThat(first.code()).isEqualTo(200);
    assertThat(selves(first)).isEqualTo(lots.reversed().subList(0, 20));
    assertThat(JsonPath.<Map<String, Object>>read(first.body(), "$._links"))
        .containsOnlyKeys("self", "next");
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
    assertThat(selves(second)).containsExactly(lots.getFirst());
    assertThat(JsonPath.<Map<String, Object>>read(second.body(), "$._links"))
        .containsOnlyKeys("self", "prev");
    assertThat(JsonPath.<String>read(second.body(), "$._links.self.href")).isEqualTo(next);
    String prev = JsonPath.read(second.body(), "$._links.prev.href");
    UriComponents prevLink = UriComponentsBuilder.fromUriString(prev).build();
    assertThat(prevLink.getPath()).isEqualTo(path);
    assertThat(prevLink.getQueryParams()).containsOnlyKeys("before");
    Http.Response back = readAsHal(prev);
    assertThat(back.code()).isEqualTo(200);
    assertThat(selves(back)).isEqualTo(lots.reversed().subList(0, 20));
    assertThat(JsonPath.<Map<String, Object>>read(back.body(), "$._links"))
        .containsOnlyKeys("self", "next");
  }

  @ParameterizedTest(name = "{0} {1}")
  @MethodSource("forgedCursorQueries")
  @Req({"H-13", "H-15"})
  void returns400WhenCursorIsForged(String query, String accept) {
    String path =
        UriComponentsBuilder.fromPath(contract.path("lots", owner.id()))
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
  @Test
  @Req({"H-13", "H-15"})
  void returns400WhenQueryHasBothCursors() {
    String next =
        JsonPath.read(readAsHal(contract.path("lots", owner.id())).body(), "$._links.next.href");
    String token =
        UriComponentsBuilder.fromUriString(next).build().getQueryParams().getFirst("after");
    String path =
        UriComponentsBuilder.fromPath(contract.path("lots", owner.id()))
            .queryParam("after", token)
            .queryParam("before", token)
            .toUriString();

    assertRefused(
        read(path, MediaType.APPLICATION_JSON_VALUE),
        MediaType.APPLICATION_JSON_VALUE,
        400,
        "Requête incorrecte");
  }

  private String create(String listingUrl) {
    String listingId =
        UriComponentsBuilder.fromUriString(listingUrl).build().getPathSegments().getLast();
    Http.Response created =
        http.send(
            HttpMethod.POST,
            contract.path("lots", owner.id()),
            "{\"listings\": [\"%s\"]}".formatted(listingId),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            owner.account().basic());
    assertThat(created.code()).isEqualTo(201);
    return created.header(HttpHeaders.LOCATION);
  }

  private static List<String> selves(Http.Response page) {
    return JsonPath.read(page.body(), "$._embedded.item[*]._links.self.href");
  }

  private Http.Response readAsHal(String path) {
    return read(path, MediaTypes.HAL_JSON_VALUE);
  }

  private Http.Response read(String path, String accept) {
    return http.get(
        path, HttpHeaders.ACCEPT, accept, HttpHeaders.AUTHORIZATION, owner.account().basic());
  }
}
