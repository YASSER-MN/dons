package fr.uca.dons.support;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

/** The answer of a refused request, as a browser and as an API client get it. */
public final class Refusals {

  private Refusals() {}

  public static void assertRefused(Http.Response refused, String accept, int status, String title) {
    assertThat(refused.code()).isEqualTo(status);
    assertThat(refused.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(refused.headerValues(HttpHeaders.ETAG)).isEmpty();
    assertThat(refused.headerValues(HttpHeaders.CONTENT_LOCATION)).isEmpty();
    if (FunctionalTest.BROWSER_ACCEPT.equals(accept)) {
      assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
      assertThat(refused.body()).contains("<h1>" + title + "</h1>");
    } else {
      assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
          .isTrue();
      assertThat(JsonPath.<Integer>read(refused.body(), "$.status")).isEqualTo(status);
      assertThat(JsonPath.<String>read(refused.body(), "$.title")).isEqualTo(title);
    }
  }
}
