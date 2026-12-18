package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Pages;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

/** The stylesheet draws the items of a list as cards when the list has the role {@code list}. */
class CollectionCardsTest extends FunctionalTest {

  private static final Pattern LIST_START = Pattern.compile("<[ou]l\\b[^>]*>");

  @ParameterizedTest
  @ValueSource(
      strings = {
        "listings",
        "favorites",
        "searches",
        "notifications",
        "lots",
        "user-conversations",
        "messages",
        "zones",
        "conditions",
        "deliveries",
        "keywords"
      })
  void everyCollectionMarksItsListAsAList(String collection) {
    Http.Response page =
        readAsTheOwner(
            contract.resource(collection), HttpHeaders.ACCEPT, MediaType.TEXT_HTML_VALUE);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    Matcher list = LIST_START.matcher(Pages.main(page.body()));
    assertThat(list.find()).as("a list in the page").isTrue();
    assertThat(list.group()).endsWith(" role=\"list\">");
  }
}
