package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Contract.Resource;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

/** WCAG 2.2, success criterion 2.4.2: each page has a title that describes its topic. */
class PageTitleTest extends FunctionalTest {

  private static final Pattern TITLE = Pattern.compile("<title>([^<]*)</title>");
  private static final Pattern HEADING = Pattern.compile("<h1>([^<]*)</h1>");

  private static final List<String> RELATIONS =
      List.of(
          "me",
          "listings",
          "keywords",
          "zones",
          "conditions",
          "deliveries",
          "favorites",
          "favorite",
          "searches",
          "notifications",
          "saved-search",
          "lots",
          "donor",
          "lot",
          "lot-item",
          "conversations",
          "start-conversation",
          "taker",
          "messages");

  @ParameterizedTest
  @ValueSource(strings = {"fr", "en"})
  void isTheHeadingAndTheSiteName(String language) {
    for (Resource resource : contract.readableRowsWith(MediaType.TEXT_HTML)) {
      Http.Response page =
          readAsTheOwner(
              resource, HttpHeaders.ACCEPT, BROWSER_ACCEPT, HttpHeaders.ACCEPT_LANGUAGE, language);

      assertThat(page.code()).as(resource.name()).isEqualTo(200);
      assertThat(page.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo(language);
      assertThat(only(TITLE, page))
          .as(resource.name())
          .isEqualTo(only(HEADING, page).strip() + " - Dons");
    }
  }

  @Test
  void differsOnEachKindOfPage() {
    Map<String, String> titles = new LinkedHashMap<>();
    for (Resource resource : contract.readableRowsWith(MediaType.TEXT_HTML)) {
      titles.put(
          contract.examplePath(resource),
          only(TITLE, readAsTheOwner(resource, HttpHeaders.ACCEPT, BROWSER_ACCEPT)));
    }
    for (String relation : RELATIONS) {
      String path = contract.path("relation", relation);
      titles.put(path, only(TITLE, read(path, 200)));
    }
    titles.put(contract.unknown(), only(TITLE, read(contract.unknown(), 404)));

    assertThat(titles.values()).as("%s", titles).doesNotHaveDuplicates();
  }

  private Http.Response read(String path, int status) {
    Http.Response page = http.get(path, HttpHeaders.ACCEPT, BROWSER_ACCEPT);
    assertThat(page.code()).as(path).isEqualTo(status);
    return page;
  }

  private static String only(Pattern element, Http.Response page) {
    List<String> texts =
        element.matcher(page.body()).results().map(result -> result.group(1)).toList();
    assertThat(texts).as("%s", element).hasSize(1);
    return texts.get(0);
  }
}
