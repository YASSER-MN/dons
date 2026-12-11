package fr.uca.dons.listing.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestUsers;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;

// Not a subclass of the replace test: every context of the test run shares one database, and a
// listing that the replace test marks given cannot be edited a second time.
@TestPropertySource(properties = "server.servlet.context-path=/dons")
class ListingReplaceUnderContextPathTest extends FunctionalTest {

  @Test
  @Req({"T-06", "F-13"})
  void returns200WithTheContentLocationAndTheLinksUnderTheContextPath() {
    String edited = contract.path("listing", TestListings.EDITED_ID);
    Http.Response read =
        http.get(
            edited,
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());
    assertThat(read.code()).isEqualTo(200);

    Http.Response response =
        http.send(
            HttpMethod.PUT,
            edited,
            """
            {"title": "Chaise pliante, sous un préfixe",
             "description": "Une chaise pliante en bois.",
             "condition": "good",
             "zone": "63",
             "delivery": "hand",
             "keywords": ["chaise"],
             "given": false}
            """,
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.IF_MATCH,
            read.header(HttpHeaders.ETAG),
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertThat(edited).startsWith("/dons/");
    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_JSON)).isTrue();
    assertThat(response.header(HttpHeaders.CONTENT_LOCATION)).isEqualTo(http.url(edited));
    assertThat(response.header(HttpHeaders.LINK))
        .contains("<" + http.url(edited) + ">", "rel=\"alternate\"", "type=\"text/html\"");
    assertThat(JsonPath.<String>read(response.body(), "$._links.self.href"))
        .isEqualTo(http.url(edited));
    assertThat(JsonPath.<String>read(response.body(), "$._links.author.href"))
        .isEqualTo(http.url(contract.path("user", TestUsers.CAMILLE_ID)));
    assertThat(JsonPath.<String>read(response.body(), "$.title"))
        .isEqualTo("Chaise pliante, sous un préfixe");
  }
}
