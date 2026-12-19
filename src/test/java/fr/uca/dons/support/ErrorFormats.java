package fr.uca.dons.support;

import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.provider.Arguments;
import org.springframework.http.MediaType;

/**
 * Test arguments for the two formats of an error: problem details for an API, a page for a browser.
 */
public final class ErrorFormats {

  private static final List<String> ACCEPTS =
      List.of(MediaType.APPLICATION_JSON_VALUE, FunctionalTest.BROWSER_ACCEPT);

  private ErrorFormats() {}

  public static Stream<Arguments> doneRowsAndAccepts() {
    return withEachAccept(new Contract("").done().stream().map(Contract.Resource::name));
  }

  public static Stream<Arguments> withEachAccept(Stream<String> values) {
    return values.flatMap(value -> ACCEPTS.stream().map(accept -> Arguments.of(value, accept)));
  }
}
