package fr.uca.dons.listing.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Http;
import fr.uca.dons.support.Pages;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;

@Req("T-06")
@TestPropertySource(properties = "server.servlet.context-path=/dons")
class ListingPageUnderContextPathTest extends ListingPageTest {

  @Test
  @Req("T-06")
  void keepsThePrefixInTheTargetOfTheLogin() {
    Http.Response page =
        http.get(
            contract.path("listing", TestListings.BICYCLE_ID), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(Pages.main(page.body()))
        .containsOnlyOnce(
            "<a href=\""
                + http.url("/dons/login")
                + "?ref&#x3D;%2Fdons%2Flistings%2F"
                + TestListings.BICYCLE_ID
                + "\">");
  }
}
