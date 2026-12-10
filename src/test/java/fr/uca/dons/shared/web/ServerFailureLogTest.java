package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * One log line for each server failure, with the method and the path of the request: no value of
 * its query and of its headers. A wrapped exception repeats the message of its cause in a line that
 * starts with "Caused by:", which belongs to the same log line.
 */
@Import({FailingController.class, UnwritableBodyController.class, FailingFilter.class})
class ServerFailureLogTest extends FunctionalTest {

  private static final String QUERY_MARKER = "query-value-that-stays-out-of-the-log";
  private static final String HEADER_MARKER = "header-value-that-stays-out-of-the-log";
  private static final String RESOLVER_LINE = "A handler failed";

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @ExtendWith(OutputCaptureExtension.class)
  void logsOneLineForAFailedHandler(String accept, CapturedOutput output) {
    Http.Response response = sendWithMarkers(FailingController.PATH, accept);

    assertServerError(response, accept);
    assertThat(linesWith(output, FailingController.SECRET)).isEqualTo(1);
    assertThat(output.getAll()).contains("A handler failed: GET /failing-handler");
    assertThat(output.getAll()).doesNotContain(QUERY_MARKER, HEADER_MARKER);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @ExtendWith(OutputCaptureExtension.class)
  void logsOneLineForABodyThatCannotBeWritten(String accept, CapturedOutput output) {
    Http.Response response = sendWithMarkers(UnwritableBodyController.PATH, accept);

    assertServerError(response, accept);
    assertThat(linesWith(output, UnwritableBodyController.MARKER)).isEqualTo(1);
    assertThat(output.getAll()).contains("A handler failed: GET /unwritable-body");
    assertThat(output.getAll()).doesNotContain(QUERY_MARKER, HEADER_MARKER);
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @ExtendWith(OutputCaptureExtension.class)
  void logsOneLineForAFailedFilter(String accept, CapturedOutput output) {
    Http.Response response = sendWithMarkers(FailingFilter.PATH, accept);

    assertServerError(response, accept);
    assertThat(linesWith(output, FailingController.SECRET)).isEqualTo(1);
    assertThat(output.getAll()).doesNotContain(RESOLVER_LINE, QUERY_MARKER, HEADER_MARKER);
  }

  private Http.Response sendWithMarkers(String path, String accept) {
    String target =
        UriComponentsBuilder.fromPath(contract.local(path))
            .queryParam("trace", QUERY_MARKER)
            .toUriString();
    return http.get(target, HttpHeaders.ACCEPT, accept, "X-Trace", HEADER_MARKER);
  }

  private static void assertServerError(Http.Response response, String accept) {
    MediaType format =
        BROWSER_ACCEPT.equals(accept) ? MediaType.TEXT_HTML : MediaType.APPLICATION_PROBLEM_JSON;
    assertThat(response.code()).as(accept).isEqualTo(500);
    assertThat(response.contentType().equalsTypeAndSubtype(format)).as(accept).isTrue();
  }

  private static long linesWith(CapturedOutput output, String marker) {
    return output
        .getAll()
        .lines()
        .filter(line -> line.contains(marker) && !line.startsWith("Caused by:"))
        .count();
  }
}
