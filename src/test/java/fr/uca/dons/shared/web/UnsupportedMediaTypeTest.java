package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

/**
 * A 415 names the types that the resource takes (RFC 9110, section 15.5.16), and for a PATCH the
 * patch formats (RFC 5789, section 2.2), in both error formats.
 */
@Import(PutAndPatchController.class)
class UnsupportedMediaTypeTest extends FunctionalTest {

  private static final String HTML_TITLE = "<h1>Type de média non pris en charge</h1>";

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"H-06", "H-13"})
  void returns415WithAcceptPatchWhenThePatchBodyIsJson(String accept) {
    Http.Response response =
        http.send(
            HttpMethod.PATCH,
            contract.local(PutAndPatchController.PATH),
            "{}",
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE);

    assertThat(response.code()).isEqualTo(415);
    assertThat(response.headerValues(HttpHeaders.ACCEPT_PATCH))
        .containsExactly(PutAndPatchController.MERGE_PATCH);
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(response.headerValues(HttpHeaders.CONTENT_LANGUAGE)).containsExactly("fr");
    if (BROWSER_ACCEPT.equals(accept)) {
      assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
      assertThat(response.body()).contains(HTML_TITLE);
    } else {
      assertThat(response.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
          .isTrue();
      assertThat(JsonPath.<Integer>read(response.body(), "$.status")).isEqualTo(415);
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"H-06", "H-13"})
  void returns415WithAcceptWhenThePutBodyIsText(String accept) {
    Http.Response response =
        http.send(
            HttpMethod.PUT,
            contract.local(PutAndPatchController.PATH),
            "a text",
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.CONTENT_TYPE,
            MediaType.TEXT_PLAIN_VALUE);

    assertThat(response.code()).isEqualTo(415);
    assertThat(response.headerValues(HttpHeaders.ACCEPT))
        .containsExactly(MediaType.APPLICATION_JSON_VALUE);
    assertThat(response.headerValues(HttpHeaders.ACCEPT_PATCH)).isEmpty();
    assertThat(response.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(response.headerValues(HttpHeaders.CONTENT_LANGUAGE)).containsExactly("fr");
    if (BROWSER_ACCEPT.equals(accept)) {
      assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
      assertThat(response.body()).contains(HTML_TITLE);
    } else {
      assertThat(response.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
          .isTrue();
      assertThat(JsonPath.<Integer>read(response.body(), "$.status")).isEqualTo(415);
    }
  }
}
