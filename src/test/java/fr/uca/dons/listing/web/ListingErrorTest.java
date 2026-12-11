package fr.uca.dons.listing.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class ListingErrorTest extends FunctionalTest {

  @Test
  @Req({"H-11", "H-13"})
  void returns404WhenNoListingHasTheId() {
    String path = contract.path("listing", TestListings.NO_SUCH_ID);

    Http.Response api = http.get(path, HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
    Http.Response browser = http.get(path, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(api.code()).isEqualTo(404);
    assertThat(api.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON)).isTrue();
    assertThat(api.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(api.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(api.headerValues(HttpHeaders.LINK)).isEmpty();
    assertThat(JsonPath.<Integer>read(api.body(), "$.status")).isEqualTo(404);
    assertThat(JsonPath.<String>read(api.body(), "$.title")).isEqualTo("Non trouvé");
    assertThat(api.body()).doesNotContain(TestListings.NO_SUCH_ID);

    assertThat(browser.code()).isEqualTo(404);
    assertThat(browser.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(browser.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(browser.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(browser.headerValues(HttpHeaders.LINK)).isEmpty();
    assertThat(browser.body()).contains("<h1>Non trouvé</h1>");
  }

  @Test
  @Req({"H-11", "H-13"})
  void returns410WhenTheListingIsDeleted() {
    String path = contract.path("listing", TestListings.DELETED_ID);

    Http.Response api = http.get(path, HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE);
    Http.Response browser = http.get(path, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(api.code()).isEqualTo(410);
    assertThat(api.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON)).isTrue();
    assertThat(api.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(api.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(api.headerValues(HttpHeaders.LAST_MODIFIED)).isEmpty();
    assertThat(api.headerValues(HttpHeaders.LINK)).isEmpty();
    assertThat(JsonPath.<Integer>read(api.body(), "$.status")).isEqualTo(410);
    assertThat(JsonPath.<String>read(api.body(), "$.title")).isEqualTo("Ressource supprimée");
    assertThat(api.body()).doesNotContain("Étagère");

    assertThat(browser.code()).isEqualTo(410);
    assertThat(browser.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(browser.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(browser.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(browser.headerValues(HttpHeaders.LAST_MODIFIED)).isEmpty();
    assertThat(browser.headerValues(HttpHeaders.LINK)).isEmpty();
    assertThat(browser.body()).contains("<h1>Ressource supprimée</h1>").doesNotContain("Étagère");
  }
}
