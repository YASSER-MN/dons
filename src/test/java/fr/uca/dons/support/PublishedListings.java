package fr.uca.dons.support;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.shared.web.MergePatch;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

/**
 * The listings that the tests of one class publish. The functional tests share one database and a
 * new listing comes first in the search, so each test deletes what it published: the search tests
 * then find their fixture rows on the pages that they expect.
 */
public final class PublishedListings {

  private final List<String> locations = new ArrayList<>();

  /** Records the URL of a listing that a test published. */
  public String add(String location) {
    locations.add(location);
    return location;
  }

  /** Publishes the JSON body as a listing of the donor, records it and returns its URL. */
  public String publish(Http http, Contract contract, TestUsers.Account donor, String body) {
    Http.Response created =
        http.send(
            HttpMethod.POST,
            contract.path("listings"),
            body,
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            donor.basic());
    assertThat(created.code()).as("the publication").isEqualTo(201);
    return add(created.header(HttpHeaders.LOCATION));
  }

  /** Marks the listing with this URL as given, as its donor. */
  public void give(Http http, TestUsers.Account donor, String location) {
    Http.Response given =
        http.send(
            HttpMethod.PATCH,
            location,
            "{\"given\": true}",
            HttpHeaders.CONTENT_TYPE,
            MergePatch.MEDIA_TYPE,
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.IF_MATCH,
            "*",
            HttpHeaders.AUTHORIZATION,
            donor.basic());
    assertThat(given.code()).as(location).isEqualTo(200);
  }

  /** Deletes each recorded listing, as its donor. */
  public void deleteAll(Http http, TestUsers.Account donor) {
    List.copyOf(locations).forEach(location -> delete(http, donor, location));
  }

  /** Deletes a listing through the API with the tag of a fresh read, and drops its record. */
  public void delete(Http http, TestUsers.Account donor, String location) {
    Http.Response read =
        http.get(
            location,
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            donor.basic());
    Http.Response deleted =
        http.send(
            HttpMethod.DELETE,
            location,
            null,
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            donor.basic(),
            HttpHeaders.IF_MATCH,
            read.header(HttpHeaders.ETAG));
    assertThat(deleted.code()).as(location).isEqualTo(204);
    locations.remove(location);
  }
}
