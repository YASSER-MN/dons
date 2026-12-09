package fr.uca.dons.identity.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import java.net.URI;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;

// Not a subclass of the registration test: every context of the test run shares one database, and
// a second registration of the same usernames would fail.
@TestPropertySource(properties = "server.servlet.context-path=/dons")
class RegistrationApiUnderContextPathTest extends FunctionalTest {

  @Test
  @Req({"T-06", "H-13"})
  void returnsTheProblemTypeUnderTheContextPath() {
    Http.Response refused =
        http.send(
            HttpMethod.POST,
            contract.path("users"),
            """
            {"username": "honore", "displayName": "Honoré", "password": "goriot1"}
            """,
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE);

    assertThat(refused.code()).isEqualTo(422);
    String type = JsonPath.read(refused.body(), "$.type");
    String path = URI.create(type).getPath();
    assertThat(path).startsWith("/dons/");
    assertThat(contract.variables("problem", path)).containsExactly(entry("code", "validation"));
    assertThat(type).isEqualTo(http.url(path));
  }
}
