package fr.uca.dons.support;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponentsBuilder;

/** The answer of a refused request, as a browser and as an API client get it. */
public final class Refusals {

  private Refusals() {}

  /** A 409 whose problem document has its own type. The page for a browser names the status. */
  public static void assertConflictOfType(
      Http.Response refused, String accept, String type, String title) {
    if (FunctionalTest.BROWSER_ACCEPT.equals(accept)) {
      assertRefused(refused, accept, 409, "Conflit");
    } else {
      assertRefused(refused, accept, 409, title);
      assertThat(JsonPath.<String>read(refused.body(), "$.type")).isEqualTo(type);
    }
  }

  /** A 422 of a creation whose body breaks one rule. The page for a browser names the status. */
  public static void assertInvalid(
      Http.Response refused, String accept, String pointer, String detail) {
    assertThat(refused.headerValues(HttpHeaders.LOCATION)).isEmpty();
    if (FunctionalTest.BROWSER_ACCEPT.equals(accept)) {
      assertRefused(refused, accept, 422, "Contenu non traitable");
    } else {
      assertRefused(refused, accept, 422, "Requête invalide");
      assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].pointer"))
          .containsExactly(pointer);
      assertThat(JsonPath.<List<String>>read(refused.body(), "$.errors[*].detail"))
          .containsExactly(detail);
    }
  }

  /** The 401 of a request without credentials, with the challenge of RFC 9110, 11.6.1. */
  public static void assertChallenged(Http.Response refused, String accept) {
    assertRefused(refused, accept, 401, "Authentification requise");
    assertThat(refused.header(HttpHeaders.WWW_AUTHENTICATE))
        .isEqualTo("Basic realm=\"dons\", charset=\"UTF-8\"");
  }

  /** The 303 of an anonymous browser to the login page, which leads back to the path. */
  public static void assertLeadsToTheLogin(Http.Response answer, String loginUrl, String path) {
    assertThat(answer.code()).isEqualTo(303);
    assertThat(answer.header(HttpHeaders.LOCATION)).isEqualTo(loginWithRef(loginUrl, path));
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(answer.body()).isEmpty();
  }

  /**
   * The URL of the login page that leads back to the path after the login. The server writes the
   * slash of the path percent-encoded.
   */
  public static String loginWithRef(String loginUrl, String path) {
    return UriComponentsBuilder.fromUriString(loginUrl)
        .queryParam("ref", URLEncoder.encode(path, StandardCharsets.UTF_8))
        .build(true)
        .toUriString();
  }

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
