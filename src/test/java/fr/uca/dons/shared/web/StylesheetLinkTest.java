package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Contract.Resource;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

/** The link to the stylesheet on every row of the contract, so that a new page is covered too. */
class StylesheetLinkTest extends FunctionalTest {

  private static final String RELATION = "rel=\"stylesheet\"";

  @Test
  void everyPageLinksTheStylesheetOnce() {
    for (Resource resource : contract.readableRowsWith(MediaType.TEXT_HTML)) {
      Http.Response page = readAsTheOwner(resource, HttpHeaders.ACCEPT, MediaType.TEXT_HTML_VALUE);

      assertThat(page.code()).as(resource.name()).isEqualTo(200);
      assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML))
          .as(resource.name())
          .isTrue();
      assertLinksTheStylesheetOnce(resource.name(), page);
    }
  }

  @Test
  void theErrorPageLinksTheStylesheetOnce() {
    Http.Response page = http.get(contract.unknown(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(404);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertLinksTheStylesheetOnce("error page", page);
  }

  @Test
  void jsonAndAtomBodiesHoldNoStylesheetLinkAndNoHeader() {
    List<MediaType> checked = new ArrayList<>();
    for (Resource resource : contract.done()) {
      if (!resource.methods().contains(HttpMethod.GET)) {
        continue;
      }
      for (MediaType type : resource.media()) {
        if (resource.isHtml(type) || resource.name().equals("style")) {
          continue;
        }
        Http.Response response = readAsTheOwner(resource, HttpHeaders.ACCEPT, type.toString());

        assertThat(response.code()).as("%s as %s", resource.name(), type).isEqualTo(200);
        assertThat(response.contentType().equalsTypeAndSubtype(type)).isTrue();
        assertThat(response.body())
            .as("%s as %s", resource.name(), type)
            .doesNotContain("<header")
            .doesNotContain("stylesheet")
            .doesNotContain(http.url(contract.path("style")));
        checked.add(type);
      }
    }
    assertThat(checked).contains(MediaType.APPLICATION_JSON, MediaType.APPLICATION_ATOM_XML);
  }

  private void assertLinksTheStylesheetOnce(String name, Http.Response page) {
    assertThat(page.body())
        .as(name)
        .containsOnlyOnce(RELATION)
        .contains("<link " + RELATION + " href=\"" + http.url(contract.path("style")) + "\">");
  }
}
