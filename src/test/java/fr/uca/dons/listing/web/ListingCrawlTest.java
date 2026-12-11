package fr.uca.dons.listing.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;

class ListingCrawlTest extends FunctionalTest {

  /** More pages than the fixtures fill: a loop in the next links ends the crawl. */
  private static final int MAX_PAGES = 50;

  @Test
  @Req({"F-03", "F-05", "H-15"})
  void reachesEveryLiveListingFromTheRoot() {
    Http.Response root =
        http.get(contract.path("root"), HttpHeaders.ACCEPT, MediaTypes.HAL_JSON_VALUE);
    String next = JsonPath.read(root.body(), "$._links['dons:listings'].href");
    List<String> reached = new ArrayList<>();

    for (int pages = 0; next != null && pages < MAX_PAGES; pages++) {
      Http.Response page = http.get(next, HttpHeaders.ACCEPT, MediaTypes.HAL_JSON_VALUE);
      assertThat(page.code()).isEqualTo(200);
      reached.addAll(JsonPath.read(page.body(), "$._embedded.item[*]._links.self.href"));
      Map<String, Object> links = JsonPath.read(page.body(), "$._links");
      next = links.containsKey("next") ? JsonPath.read(page.body(), "$._links.next.href") : null;
    }

    assertThat(next).as("the last page has no next link").isNull();
    assertThat(reached).doesNotHaveDuplicates();
    assertThat(reached)
        .containsAll(
            Stream.of(
                    TestListings.BICYCLE_ID,
                    TestListings.LAMP_ID,
                    TestListings.MARKUP_ID,
                    TestListings.TIE_LOWER_ID,
                    TestListings.TIE_HIGHER_ID,
                    TestListings.PERCENT_ID,
                    TestListings.UNDERSCORE_AND_BACKSLASH_ID,
                    TestListings.OLD_SECOND_ID,
                    TestListings.OLD_NEWEST_ID)
                .map(id -> http.url(contract.path("listing", id)))
                .toList())
        .doesNotContain(http.url(contract.path("listing", TestListings.DELETED_ID)));
  }
}
