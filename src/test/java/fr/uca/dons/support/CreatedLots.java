package fr.uca.dons.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

/** The lots that the tests of one class create. Each test deletes what it created. */
public final class CreatedLots {

  private record Created(String location, TestUsers.Account creator) {}

  private final List<Created> lots = new ArrayList<>();

  /** Records the URL of a lot that a test created. */
  public String add(String location, TestUsers.Account creator) {
    lots.add(new Created(location, creator));
    return location;
  }

  /** Creates a lot of the listings with these URLs, records it and returns its URL. */
  public String create(
      Http http, Contract contract, TestUsers.Registered creator, String... listingUrls) {
    Http.Response created =
        http.send(
            HttpMethod.POST,
            contract.path("lots", creator.id()),
            body(Arrays.stream(listingUrls).map(Urls::lastSegment).toArray(String[]::new)),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            creator.account().basic());
    assertThat(created.code()).as("the creation of the lot").isEqualTo(201);
    return add(created.header(HttpHeaders.LOCATION), creator.account());
  }

  /** Drops the record of a lot that the test deletes itself. */
  public void forget(String location) {
    lots.removeIf(lot -> lot.location().equals(location));
  }

  /** Deletes each recorded lot through the API, as its creator, with the tag of a fresh read. */
  public void deleteAll(Http http) {
    for (Created lot : lots) {
      Http.Response read =
          http.get(
              lot.location(),
              HttpHeaders.ACCEPT,
              MediaType.APPLICATION_JSON_VALUE,
              HttpHeaders.AUTHORIZATION,
              lot.creator().basic());
      Http.Response deleted =
          http.send(
              HttpMethod.DELETE,
              lot.location(),
              null,
              HttpHeaders.ACCEPT,
              MediaType.APPLICATION_JSON_VALUE,
              HttpHeaders.AUTHORIZATION,
              lot.creator().basic(),
              HttpHeaders.IF_MATCH,
              read.header(HttpHeaders.ETAG));
      assertThat(deleted.code()).as(lot.location()).isEqualTo(204);
    }
    lots.clear();
  }

  /** The JSON body that creates a lot of these listings. */
  public static String body(String... listingIds) {
    return Arrays.stream(listingIds)
        .map(id -> "\"" + id + "\"")
        .collect(Collectors.joining(", ", "{\"listings\": [", "]}"));
  }
}
