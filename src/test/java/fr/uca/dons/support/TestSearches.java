package fr.uca.dons.support;

import java.net.URI;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

/**
 * The saved searches of db/testdata, which no test writes but the race test of {@link
 * #RACED_SEARCH_ID}, and the API steps of a test that creates its own search and deletes it after
 * itself.
 */
public final class TestSearches {

  /** A search of camille with a text, a zone and the keywords {@code velo} and {@code enfant}. */
  public static final String CAMILLE_SEARCH_ID = "5a7c9e1b-3d5f-4a2c-8e4b-6c8d0f2a4b01";

  /** A search of dominique with no filter and notify off. */
  public static final String DOMINIQUE_SEARCH_ID = "5a7c9e1b-3d5f-4a2c-8e4b-6c8d0f2a4b02";

  /** Two searches of camille, older than {@link #CAMILLE_SEARCH_ID}, that share their instant. */
  public static final String TIE_HIGHER_ID = "5a7c9e1b-3d5f-4a2c-8e4b-6c8d0f2a4b04";

  public static final String TIE_LOWER_ID = "5a7c9e1b-3d5f-4a2c-8e4b-6c8d0f2a4b03";

  /**
   * A search of dominique with the text {@code lampe} and notify off, which only the race test
   * writes: each of its writes meets a concurrent write first.
   */
  public static final String RACED_SEARCH_ID = "5a7c9e1b-3d5f-4a2c-8e4b-6c8d0f2a4b05";

  /**
   * A search of dominique in zone 43 with notify off, that no test writes. It holds three of the
   * notifications of {@link TestNotifications}.
   */
  public static final String DOMINIQUE_QUIET_SEARCH_ID = "5a7c9e1b-3d5f-4a2c-8e4b-6c8d0f2a4b06";

  private TestSearches() {}

  public static String lampSearch(boolean notifies) {
    return """
    {"text": "Lampe", "zone": "63", "keywords": ["lampe", "bureau"], "notify": %s}
    """
        .formatted(notifies);
  }

  /** Saves the JSON body as a search of the owner and returns the path of the new search. */
  public static String create(
      Http http, Contract contract, TestUsers.Registered owner, String body) {
    Http.Response created =
        http.send(
            HttpMethod.POST,
            contract.path("searches", owner.id()),
            body,
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            owner.account().basic());
    if (created.code() != 201) {
      throw new AssertionError("The save of a search gave " + created.code());
    }
    return URI.create(created.header(HttpHeaders.LOCATION)).getPath();
  }

  /** Deletes the search with this path or URL with its current tag, as its owner. */
  public static void delete(Http http, TestUsers.Account owner, String location) {
    Http.Response read =
        http.get(
            location,
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            owner.basic());
    Http.Response deleted =
        http.send(
            HttpMethod.DELETE,
            location,
            null,
            HttpHeaders.IF_MATCH,
            read.header(HttpHeaders.ETAG),
            HttpHeaders.AUTHORIZATION,
            owner.basic());
    if (deleted.code() != 204) {
      throw new AssertionError("The delete of " + location + " gave " + deleted.code());
    }
  }
}
