package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.AllowHeader;
import fr.uca.dons.support.Contract;
import fr.uca.dons.support.Contract.Resource;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestUsers;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

/**
 * TRACE is a method that no row lists, so it answers as any other such method, with no echo of the
 * request headers in the body. The servlet echo leaves the cookie out; the cookie test guards any
 * other echo.
 */
class TraceTest extends FunctionalTest {

  /** A header that an echo of the request would copy into the body. */
  private static final String MARKER_HEADER = "X-Trace-Marker";

  private static final String MARKER = "trace-marker-5d1e";

  private static final List<String> ACCEPTS =
      List.of(MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT);

  @ParameterizedTest(name = "{0}: {1}")
  @MethodSource("doneRowsAndAccepts")
  @Req({"H-04", "S-10"})
  void returns405WithTheContractMethodsAndNoEchoForTrace(String row, String accept) {
    Resource resource = contract.resource(row);

    Http.Response response = trace(contract.examplePath(resource), accept);

    assertThat(response.code()).isEqualTo(405);
    assertThat(AllowHeader.of(response)).isEqualTo(AllowHeader.of(resource));
    assertThat(response.contentType().equalsTypeAndSubtype(formatOf(accept)))
        .as("%s, got %s", formatOf(accept), response.contentType())
        .isTrue();
    assertThat(response.body()).doesNotContain(MARKER);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"H-11", "S-10"})
  void returns404AndNoEchoForTraceOnAnUnknownPath(String accept) {
    Http.Response response = trace(contract.unknown(), accept);

    assertThat(response.code()).isEqualTo(404);
    assertThat(response.contentType().equalsTypeAndSubtype(formatOf(accept)))
        .as("%s, got %s", formatOf(accept), response.contentType())
        .isTrue();
    assertThat(response.body()).doesNotContain(MARKER);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"S-08", "S-10"})
  void echoesNoCookieForTraceWithTheAuthCookie(String accept) {
    String cookie = TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE));
    String token = cookie.substring(cookie.indexOf('=') + 1);

    Http.Response response = trace(contract.path("root"), accept, HttpHeaders.COOKIE, cookie);

    assertThat(response.code()).isEqualTo(405);
    assertThat(response.contentType().equalsTypeAndSubtype(formatOf(accept)))
        .as("%s, got %s", formatOf(accept), response.contentType())
        .isTrue();
    assertThat(response.body()).doesNotContain(token).doesNotContain(MARKER);
  }

  static Stream<Arguments> doneRowsAndAccepts() {
    return new Contract("")
        .done().stream()
            .flatMap(
                resource -> ACCEPTS.stream().map(accept -> Arguments.of(resource.name(), accept)));
  }

  private Http.Response trace(String path, String accept, String... otherHeaders) {
    List<String> headers =
        new ArrayList<>(List.of(HttpHeaders.ACCEPT, accept, MARKER_HEADER, MARKER));
    headers.addAll(List.of(otherHeaders));
    return http.sendRaw(HttpMethod.TRACE, path, null, null, headers.toArray(String[]::new));
  }

  private static MediaType formatOf(String accept) {
    return BROWSER_ACCEPT.equals(accept) ? MediaType.TEXT_HTML : MediaType.APPLICATION_PROBLEM_JSON;
  }
}
