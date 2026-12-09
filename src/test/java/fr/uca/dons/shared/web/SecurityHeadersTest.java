package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;

@Import(ServerErrorSource.class)
class SecurityHeadersTest extends FunctionalTest {

  @Test
  @Req("S-10")
  void returnsTheFourHeadersOnAPageAnApiAnswerAndAnError() {
    List<Http.Response> responses =
        List.of(
            http.get(contract.path("root"), HttpHeaders.ACCEPT, BROWSER_ACCEPT),
            http.get(contract.path("root")),
            http.get(contract.unknown(), HttpHeaders.ACCEPT, BROWSER_ACCEPT),
            http.get(contract.unknown()),
            http.get(contract.local(ServerErrorSource.PATH), HttpHeaders.ACCEPT, BROWSER_ACCEPT),
            http.get(contract.local(ServerErrorSource.PATH)));

    assertThat(responses)
        .extracting(Http.Response::code)
        .containsExactly(200, 200, 404, 404, 409, 409);
    for (Http.Response response : responses) {
      assertThat(response.header("Content-Security-Policy"))
          .isEqualTo(
              "default-src 'self'; img-src 'self' data:; object-src 'none'; base-uri 'none';"
                  + " form-action 'self'; frame-ancestors 'none'");
      assertThat(response.header("X-Content-Type-Options")).isEqualTo("nosniff");
      assertThat(response.header("X-Frame-Options")).isEqualTo("DENY");
      assertThat(response.header("Referrer-Policy")).isEqualTo("strict-origin-when-cross-origin");
      assertThat(response.header("Permissions-Policy"))
          .isEqualTo("geolocation=(), camera=(), microphone=()");
      assertThat(response.headerValues("Strict-Transport-Security")).isEmpty();
    }
  }
}
