package fr.uca.dons.support;

import static org.assertj.core.api.Assertions.assertThat;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

/** What the create form and the edit form of a lot have in common. */
public final class LotForms {

  private LotForms() {}

  /** The checkbox of a listing. The title is the text after HTML escaping. */
  public static String choice(String listing, String title, boolean checked) {
    String id = Urls.lastSegment(listing);
    return """
    <p>
    <input type="checkbox" id="listing-%s" name="listings" value="%s"%s>
    <label for="listing-%s">%s</label>
    </p>
    """
        .formatted(id, id, checked ? " checked" : "", id, title);
  }

  /** Asserts a page with the message as its only error. Each test checks the form of the page. */
  public static void assertPageWithError(Http.Response answer, int status, String message) {
    assertThat(answer.code()).isEqualTo(status);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.headerValues(HttpHeaders.LOCATION)).isEmpty();
    assertThat(answer.body()).contains("<ul role=\"alert\">\n<li>" + message + "</li>\n</ul>");
  }
}
