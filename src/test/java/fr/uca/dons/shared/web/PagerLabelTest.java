package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Pages;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpHeaders;

class PagerLabelTest extends FunctionalTest {

  @ParameterizedTest
  @CsvSource({"fr, Pages de la liste", "en, Pages of the list"})
  @Req("T-10")
  void namesThePager(String language, String label) {
    String secondPage =
        TestListings.searchOfTheOldListings(http.url(contract.path("listings")))
            .queryParam("after", TestListings.OLD_NEWEST_ID)
            .toUriString();

    Http.Response page =
        http.get(
            secondPage, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.ACCEPT_LANGUAGE, language);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo(language);
    assertThat(Pages.main(page.body()))
        .containsOnlyOnce("<nav")
        .contains("<nav aria-label=\"" + label + "\">");
  }
}
