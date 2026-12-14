package fr.uca.dons.shared.web;

import fr.uca.dons.shared.PageDirection;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;

/**
 * The text form of a keyset cursor in a page link: its parts, separated by spaces, in URL-safe
 * base64. Each reader refuses with 400 a token that no link of the server holds.
 */
public final class CursorTokens {

  private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
  private static final Base64.Decoder DECODER = Base64.getUrlDecoder();
  private static final Pattern ID = Pattern.compile(PathPatterns.UUID);

  /**
   * Years 1 to 9999: PostgreSQL stores a timestamp up to year 294276, and {@code OffsetDateTime}
   * fails on {@code Instant.MAX}, so a wider instant would be a 500.
   */
  private static final Instant EARLIEST = Instant.parse("0001-01-01T00:00:00Z");

  private static final Instant LATEST = Instant.parse("9999-12-31T23:59:59.999999999Z");

  private CursorTokens() {}

  public static String write(Object... parts) {
    String text = String.join(" ", Arrays.stream(parts).map(String::valueOf).toList());
    return ENCODER.encodeToString(text.getBytes(StandardCharsets.UTF_8));
  }

  /**
   * The cursor of a page query, read from the token of the parameter that names its direction, or
   * none for the first page. A query with both parameters is refused with 400.
   */
  public static <C> C read(
      String after, String before, BiFunction<String, PageDirection, C> cursorOfToken) {
    if (after != null && before != null) {
      throw invalid();
    }
    if (before != null) {
      return cursorOfToken.apply(before, PageDirection.BEFORE);
    }
    return after == null ? null : cursorOfToken.apply(after, PageDirection.AFTER);
  }

  /** The parts of a token, refused with 400 unless there are exactly {@code count} of them. */
  public static List<String> read(String token, int count) {
    String[] parts = decoded(token).split(" ", -1);
    if (parts.length != count) {
      throw invalid();
    }
    return List.of(parts);
  }

  /** An instant within the range of a timestamp column, or 400. */
  public static Instant instant(String text) {
    Instant instant;
    try {
      instant = Instant.parse(text);
    } catch (DateTimeParseException notAnInstant) {
      throw invalid();
    }
    if (instant.isBefore(EARLIEST) || instant.isAfter(LATEST)) {
      throw invalid();
    }
    return instant;
  }

  /** UUID.fromString also takes upper case, which no link of the server holds, so it gets 400. */
  public static UUID id(String text) {
    if (!ID.matcher(text).matches()) {
      throw invalid();
    }
    return UUID.fromString(text);
  }

  public static ErrorResponseException invalid() {
    return new ErrorResponseException(HttpStatus.BAD_REQUEST);
  }

  private static String decoded(String token) {
    try {
      return new String(DECODER.decode(token), StandardCharsets.UTF_8);
    } catch (IllegalArgumentException notBase64) {
      throw invalid();
    }
  }
}
