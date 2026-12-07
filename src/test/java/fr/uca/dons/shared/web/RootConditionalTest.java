package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestApplication;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class RootConditionalTest extends FunctionalTest {

  private static final List<String> JSON_FAMILY =
      List.of(
          MediaTypes.HAL_FORMS_JSON_VALUE,
          MediaTypes.HAL_JSON_VALUE,
          MediaType.APPLICATION_JSON_VALUE);

  @ParameterizedTest
  @ValueSource(strings = {BROWSER_ACCEPT, "application/prs.hal-forms+json", "application/json"})
  @Req({"H-07", "H-08"})
  void returns304WithEtagCacheControlAndVaryWhenTagIsCurrent(String accept) {
    Http.Response first = http.get(root(), HttpHeaders.ACCEPT, accept);
    String tag = first.header(HttpHeaders.ETAG);

    Http.Response second =
        http.get(root(), HttpHeaders.ACCEPT, accept, HttpHeaders.IF_NONE_MATCH, tag);

    assertThat(first.code()).isEqualTo(200);
    assertThat(tag.startsWith("W/")).isEqualTo(accept.equals(BROWSER_ACCEPT));
    assertThat(second.code()).isEqualTo(304);
    assertThat(second.body()).isEmpty();
    assertThat(second.header(HttpHeaders.ETAG)).isEqualTo(tag);
    assertThat(second.header(HttpHeaders.CACHE_CONTROL))
        .isEqualTo(first.header(HttpHeaders.CACHE_CONTROL));
    assertThat(second.header(HttpHeaders.VARY)).isEqualTo(first.header(HttpHeaders.VARY));
  }

  @Test
  @Req("H-07")
  void returnsThreeDifferentStrongTagsForTheThreeJsonMediaTypes() {
    List<String> tags = new ArrayList<>();
    for (String type : JSON_FAMILY) {
      tags.add(http.get(root(), HttpHeaders.ACCEPT, type).header(HttpHeaders.ETAG));
    }

    assertThat(tags).allMatch(tag -> tag.startsWith("\"")).doesNotHaveDuplicates();
  }

  @Test
  @Req("H-08")
  void returns200WhenIfNoneMatchHoldsTheTagOfAnotherMediaType() {
    String halTag =
        http.get(root(), HttpHeaders.ACCEPT, MediaTypes.HAL_JSON_VALUE).header(HttpHeaders.ETAG);

    Http.Response response =
        http.get(
            root(),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_FORMS_JSON_VALUE,
            HttpHeaders.IF_NONE_MATCH,
            halTag);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.ETAG)).isNotEqualTo(halTag);
    assertThat(response.body()).contains("_links");
  }

  /**
   * Each start listens on another port, and the links hold the port. The forwarded headers give
   * both starts the same public URL, as a reverse proxy does for two instances.
   */
  @Test
  @Req("H-08")
  void returnsTheSameTagAfterAContextRestart() {
    List<String> firstStart = tagsOfANewStart();
    List<String> secondStart = tagsOfANewStart();

    assertThat(firstStart).hasSize(JSON_FAMILY.size() + 1).doesNotHaveDuplicates();
    assertThat(secondStart).isEqualTo(firstStart);
  }

  @Test
  @Req("H-07")
  void returnsAnotherTagWhenTheLanguageChanges() {
    for (String accept : List.of(BROWSER_ACCEPT, MediaTypes.HAL_FORMS_JSON_VALUE)) {
      String french = http.get(root(), HttpHeaders.ACCEPT, accept).header(HttpHeaders.ETAG);
      String english =
          http.get(root(), HttpHeaders.ACCEPT, accept, HttpHeaders.ACCEPT_LANGUAGE, "en")
              .header(HttpHeaders.ETAG);

      assertThat(english).as(accept).isNotEqualTo(french);
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {BROWSER_ACCEPT, "application/prs.hal-forms+json"})
  @Req("H-07")
  void keepsTheHandlerCacheControlUnderSpringSecurity(String accept) {
    Http.Response response = http.get(root(), HttpHeaders.ACCEPT, accept);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("public, max-age=300");
    assertThat(response.headerValues(HttpHeaders.PRAGMA)).isEmpty();
    assertThat(response.headerValues(HttpHeaders.EXPIRES)).isEmpty();
  }

  private List<String> tagsOfANewStart() {
    try (ConfigurableApplicationContext context =
        TestApplication.start(
            "--spring.profiles.active=test", "--server.servlet.context-path=" + contextPath())) {
      Http restarted = TestApplication.http(context);
      List<String> tags = new ArrayList<>();
      for (String accept :
          List.of(BROWSER_ACCEPT, JSON_FAMILY.get(0), JSON_FAMILY.get(1), JSON_FAMILY.get(2))) {
        tags.add(
            restarted
                .get(
                    root(),
                    HttpHeaders.ACCEPT,
                    accept,
                    "X-Forwarded-Proto",
                    "https",
                    "X-Forwarded-Host",
                    "dons.example")
                .header(HttpHeaders.ETAG));
      }
      return tags;
    }
  }

  private String root() {
    return contract.path("root");
  }
}
