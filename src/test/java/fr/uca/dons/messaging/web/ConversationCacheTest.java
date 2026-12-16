package fr.uca.dons.messaging.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Alternates;
import fr.uca.dons.support.EntityTags;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Refusals;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestConversations;
import fr.uca.dons.support.TestUsers;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class ConversationCacheTest extends FunctionalTest {

  @ParameterizedTest
  @ValueSource(strings = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
  void givesAStrongTagToTheAcceptedJsonType(String accept) {
    Http.Response answer = read(accept);

    assertThat(answer.code()).isEqualTo(200);
    assertThat(answer.contentType().equalsTypeAndSubtype(MediaType.parseMediaType(accept)))
        .isTrue();
    assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(answer.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(answer.header(HttpHeaders.ETAG)).matches(EntityTags.STRONG);
    String url = http.url(contract.path("conversation", TestConversations.ABOUT_A_LISTING_ID));
    assertThat(answer.headerValues(HttpHeaders.LINK))
        .singleElement()
        .satisfies(link ->
            assertThat(link).contains("<" + url + ">", "rel=\"alternate\"", "type=\"text/html\""));
    assertThat(answer.body()).contains("\"lastMessageAt\":\"2026-06-12T09:00:00Z\"");
  }

  @Test
  void givesAWeakTagToThePage() {
    Http.Response page = read(BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(page.header(HttpHeaders.ETAG)).startsWith("W/\"");
    assertThat(page.body()).contains("<h1>Conversation</h1>");
  }

  /** RFC 9110, section 15.4.5: a 304 carries the headers that a 200 would have sent. */
  @ParameterizedTest
  @ValueSource(strings = {MediaTypes.HAL_JSON_VALUE, BROWSER_ACCEPT})
  @Req("H-08")
  void returns304WithTheHeadersOfTheOkWhenTagIsCurrent(String accept) {
    Http.Response ok = read(accept);

    Http.Response notModified =
        http.get(
            contract.path("conversation", TestConversations.ABOUT_A_LISTING_ID),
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

  /** No representation of a conversation holds a template, so there is no HAL-FORMS to give. */
  @Test
  @Req("H-05")
  void returns406WhenTheClientAcceptsOnlyHalForms() {
    Http.Response refused = read(MediaTypes.HAL_FORMS_JSON_VALUE);

    Refusals.assertRefused(refused, MediaType.APPLICATION_JSON_VALUE, 406, "Non acceptable");
    Alternates.assertTheAlternates(
        http.url(contract.path("conversation", TestConversations.ABOUT_A_LISTING_ID)),
        refused.headerValues(HttpHeaders.LINK),
        List.of(
            MediaType.TEXT_HTML_VALUE,
            MediaTypes.HAL_JSON_VALUE,
            MediaType.APPLICATION_JSON_VALUE));
  }

  private Http.Response read(String accept) {
    return http.get(
        contract.path("conversation", TestConversations.ABOUT_A_LISTING_ID),
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.AUTHORIZATION,
        TestUsers.CAMILLE.basic());
  }
}
