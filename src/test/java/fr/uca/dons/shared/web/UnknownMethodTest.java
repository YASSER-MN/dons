package fr.uca.dons.shared.web;

import static fr.uca.dons.support.Refusals.assertRefused;
import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.ErrorFormats;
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
import org.springframework.http.MediaType;

/** RFC 9110, section 9.1: 501 to a method that the server does not know, 405 to one it knows. */
class UnknownMethodTest extends FunctionalTest {

  /** A method of WebDAV (RFC 4918, section 9.1). */
  private static final String PROPFIND = "PROPFIND";

  @ParameterizedTest(name = "{0}: {1}")
  @MethodSource("fr.uca.dons.support.ErrorFormats#doneRowsAndAccepts")
  @Req({"H-13", "S-10"})
  void returns501ForAnUnknownMethodOnEachResource(String row, String accept) {
    assertUnknown(send(PROPFIND, contract.examplePath(contract.resource(row)), accept), accept);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"H-13", "S-10"})
  void returns501ForAnUnknownMethodOnAnUnknownPath(String accept) {
    assertUnknown(send(PROPFIND, contract.unknown(), accept), accept);
  }

  /** The CSRF filter would answer 403 to this request, as to any method that can change a state. */
  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"H-13", "S-10"})
  void returns501ForAnUnknownMethodWithTheAuthCookieAndNoCsrfToken(String accept) {
    String cookie = TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE));

    Http.Response response =
        send(PROPFIND, contract.path("root"), accept, HttpHeaders.COOKIE, cookie);

    assertUnknown(response, accept);
  }

  static Stream<Arguments> otherUnknownMethodsAndAccepts() {
    return ErrorFormats.withEachAccept(Stream.of("QUERY", "get"));
  }

  /** Spring MVC knows QUERY, but no resource has it. A method name is case-sensitive. */
  @ParameterizedTest(name = "{0}: {1}")
  @MethodSource("otherUnknownMethodsAndAccepts")
  @Req({"H-13", "S-10"})
  void returns501ForAMethodOutsideTheKnownNames(String method, String accept) {
    assertUnknown(send(method, contract.path("root"), accept), accept);
  }

  private Http.Response send(String method, String path, String accept, String... otherHeaders) {
    List<String> headers = new ArrayList<>(List.of(HttpHeaders.ACCEPT, accept));
    headers.addAll(List.of(otherHeaders));
    return http.sendRaw(method, path, null, null, headers.toArray(String[]::new));
  }

  private static void assertUnknown(Http.Response response, String accept) {
    assertRefused(response, accept, 501, "Méthode non implémentée");
    assertThat(response.headerValues(HttpHeaders.VARY)).containsExactly(Http.VARY);
    assertThat(response.headerValues(HttpHeaders.ALLOW)).isEmpty();
  }
}
