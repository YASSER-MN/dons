package fr.uca.dons.social.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import fr.uca.dons.shared.PageDirection;
import fr.uca.dons.social.application.FavoriteCursor;
import fr.uca.dons.support.TestListings;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;

class FavoriteCursorTokenTest {

  private static final UUID LISTING = UUID.fromString(TestListings.BICYCLE_ID);

  // With microseconds, the precision of the column: a coarser token would move the edge.
  private static final Instant ADDED_AT = Instant.parse("2026-12-13T10:00:00.123456Z");

  @Test
  void readsTheTokenThatItWrites() {
    String token =
        FavoriteCursorToken.write(new FavoriteCursor(ADDED_AT, LISTING, PageDirection.AFTER));

    FavoriteCursor cursor = FavoriteCursorToken.read(token, PageDirection.BEFORE);

    assertThat(token).matches("[A-Za-z0-9_-]+");
    assertThat(cursor).isEqualTo(new FavoriteCursor(ADDED_AT, LISTING, PageDirection.BEFORE));
  }

  /** The links write an id in lower case, so another spelling is no link of the server. */
  @ParameterizedTest(name = "{0}")
  @MethodSource("malformedTokens")
  void refusesATokenThatDoesNotDecode(String broken, String token) {
    assertThatThrownBy(() -> FavoriteCursorToken.read(token, PageDirection.AFTER))
        .isInstanceOfSatisfying(
            ErrorResponseException.class,
            refusal -> assertThat(refusal.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
  }

  static Stream<Arguments> malformedTokens() {
    return Stream.of(
        Arguments.of("not Base64", "%%%"),
        Arguments.of("no space", encoded("2026-12-13T10:00:00Z")),
        Arguments.of("two spaces", encoded("2026-12-13T10:00:00Z " + LISTING + " x")),
        Arguments.of("bad instant", encoded("x " + LISTING)),
        Arguments.of("instant after year 9999", encoded("+10000-01-01T00:00:00Z " + LISTING)),
        Arguments.of("instant before year 1", encoded("0000-12-31T23:59:59Z " + LISTING)),
        Arguments.of(
            "id not in the UUID form",
            encoded("2026-12-13T10:00:00Z " + LISTING.toString().toUpperCase(Locale.ROOT))));
  }

  private static String encoded(String text) {
    return Base64.getUrlEncoder()
        .withoutPadding()
        .encodeToString(text.getBytes(StandardCharsets.UTF_8));
  }
}
