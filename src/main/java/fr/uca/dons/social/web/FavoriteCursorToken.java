package fr.uca.dons.social.web;

import fr.uca.dons.shared.PageDirection;
import fr.uca.dons.shared.web.PathPatterns;
import fr.uca.dons.social.application.FavoriteCursor;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Base64;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;

/**
 * The text form of a favourite cursor in a page link: the instant and the listing id of the edge
 * favourite, so that the link stays a position after that favourite is removed.
 */
final class FavoriteCursorToken {

  private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
  private static final Base64.Decoder DECODER = Base64.getUrlDecoder();
  private static final Pattern LISTING_ID = Pattern.compile(PathPatterns.UUID);

  /**
   * Years 1 to 9999: PostgreSQL stores a timestamp up to year 294276, and {@code OffsetDateTime}
   * fails on {@code Instant.MAX}, so a wider instant would be a 500.
   */
  private static final Instant EARLIEST = Instant.parse("0001-01-01T00:00:00Z");

  private static final Instant LATEST = Instant.parse("9999-12-31T23:59:59.999999999Z");

  private FavoriteCursorToken() {}

  /** The direction is not in the token: the query parameter that carries it names it. */
  static String write(FavoriteCursor cursor) {
    String text = cursor.addedAt() + " " + cursor.listingId();
    return ENCODER.encodeToString(text.getBytes(StandardCharsets.UTF_8));
  }

  /** The cursor of a page query, or none for the first page. */
  static FavoriteCursor read(String after, String before) {
    if (after != null && before != null) {
      throw invalid();
    }
    if (before != null) {
      return read(before, PageDirection.BEFORE);
    }
    return after == null ? null : read(after, PageDirection.AFTER);
  }

  /** Refuses with 400 a token that this class did not write. */
  static FavoriteCursor read(String token, PageDirection direction) {
    String[] parts = decoded(token).split(" ", -1);
    // UUID.fromString also takes upper case, which no link of the server holds.
    if (parts.length != 2 || !LISTING_ID.matcher(parts[1]).matches()) {
      throw invalid();
    }
    Instant addedAt = instant(parts[0]);
    if (addedAt.isBefore(EARLIEST) || addedAt.isAfter(LATEST)) {
      throw invalid();
    }
    return new FavoriteCursor(addedAt, UUID.fromString(parts[1]), direction);
  }

  private static Instant instant(String text) {
    try {
      return Instant.parse(text);
    } catch (DateTimeParseException notAnInstant) {
      throw invalid();
    }
  }

  private static String decoded(String token) {
    try {
      return new String(DECODER.decode(token), StandardCharsets.UTF_8);
    } catch (IllegalArgumentException notBase64) {
      throw invalid();
    }
  }

  private static ErrorResponseException invalid() {
    return new ErrorResponseException(HttpStatus.BAD_REQUEST);
  }
}
