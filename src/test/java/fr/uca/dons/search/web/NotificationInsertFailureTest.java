package fr.uca.dons.search.web;

import static fr.uca.dons.support.Refusals.assertRefused;
import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.search.application.FailingNotificationInsert;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.TestUsers;
import java.util.Map;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.Import;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponentsBuilder;

/** A listing and its notifications are stored together or not at all. */
@Import(FailingNotificationInsert.class)
class NotificationInsertFailureTest extends FunctionalTest {

  private static final String HOURGLASS_LISTING =
      """
      {"title": "Sablier en verre",
       "description": "Un sablier de trois minutes.",
       "condition": "good",
       "zone": "03",
       "delivery": "hand",
       "keywords": []}
      """;

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  void storesNoListingWhenItsNotificationsFail(String accept) {
    Http.Response failed =
        http.send(
            HttpMethod.POST,
            contract.path("listings"),
            HOURGLASS_LISTING,
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic());

    assertRefused(failed, accept, 500, "Erreur interne du serveur");
    assertThat(failed.headerValues(HttpHeaders.LOCATION)).isEmpty();
    Http.Response found =
        http.get(
            UriComponentsBuilder.fromPath(contract.path("listings"))
                .queryParam("q", "sablier")
                .toUriString(),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE);
    assertThat(found.code()).isEqualTo(200);
    assertThat(found.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(JsonPath.<Map<String, Object>>read(found.body(), "$"))
        .doesNotContainKey("_embedded");
  }
}
