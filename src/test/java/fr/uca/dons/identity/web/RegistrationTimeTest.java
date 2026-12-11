package fr.uca.dons.identity.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import java.net.URI;
import org.junit.jupiter.api.Test;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

/**
 * Runs with the clock of the application, not {@code FixedClock}: the fixed instant has no fraction
 * of a second, so it cannot show a time that the database stores with less precision.
 */
class RegistrationTimeTest extends FunctionalTest {

  @Test
  @Req("F-14")
  void returnsTheSameRegistrationTimeInThe201AndInALaterGet() {
    Http.Response created =
        http.send(
            HttpMethod.POST,
            contract.path("users"),
            """
            {"username": "gustave_flaubert", "displayName": "Gustave Flaubert", "password": "salammbo-1862"}
            """,
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE);

    assertThat(created.code()).isEqualTo(201);
    assertThat(created.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(created.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    String profile = URI.create(created.header(HttpHeaders.LOCATION)).getPath();

    Http.Response stored = http.get(profile);

    assertThat(stored.code()).isEqualTo(200);
    assertThat(stored.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
    assertThat(JsonPath.<String>read(stored.body(), "$.displayName")).isEqualTo("Gustave Flaubert");
    assertThat(JsonPath.<String>read(stored.body(), "$.registeredAt"))
        .isEqualTo(JsonPath.<String>read(created.body(), "$.registeredAt"));
  }
}
