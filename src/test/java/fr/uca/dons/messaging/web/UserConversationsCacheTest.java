package fr.uca.dons.messaging.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.EntityTags;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestUsers;
import java.util.List;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class UserConversationsCacheTest extends FunctionalTest {

  @ParameterizedTest
  @ValueSource(
      strings = {
        MediaTypes.HAL_FORMS_JSON_VALUE,
        MediaTypes.HAL_JSON_VALUE,
        MediaType.APPLICATION_JSON_VALUE
      })
  void givesAStrongTagToTheAcceptedJsonType(String accept) {
    Http.Response answer = read(accept);

    assertThat(answer.code()).isEqualTo(200);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.parseMediaType(accept)))
        .isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(answer.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(answer.header(HttpHeaders.ETAG)).matches(EntityTags.STRONG);
    assertThat(answer.body()).contains("\"lastMessageAt\":\"2026-06-12T09:00:00Z\"");
  }

  /** RFC 9110, section 15.4.5: a 304 carries the headers that a 200 would have sent. */
  @ParameterizedTest
  @ValueSource(strings = {MediaTypes.HAL_FORMS_JSON_VALUE, BROWSER_ACCEPT})
  @Req("H-08")
  void returns304WithTheHeadersOfTheOkWhenTagIsCurrent(String accept) {
    Http.Response ok = read(accept);

    Http.Response notModified =
        http.get(
            contract.path("user-conversations", TestUsers.CAMILLE_ID),
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic(),
            HttpHeaders.IF_NONE_MATCH,
            ok.header(HttpHeaders.ETAG));

    assertThat(notModified.code()).isEqualTo(304);
    for (String name :
        List.of(
            HttpHeaders.ETAG,
            HttpHeaders.CACHE_CONTROL,
            HttpHeaders.CONTENT_LANGUAGE,
            HttpHeaders.LINK,
            HttpHeaders.VARY)) {
      assertThat(notModified.headerValues(name)).as(name).isEqualTo(ok.headerValues(name));
    }
    assertThat(notModified.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("private, no-cache");
    assertThat(notModified.body()).isEmpty();
  }

  private Http.Response read(String accept) {
    return http.get(
        contract.path("user-conversations", TestUsers.CAMILLE_ID),
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.AUTHORIZATION,
        TestUsers.CAMILLE.basic());
  }
}
