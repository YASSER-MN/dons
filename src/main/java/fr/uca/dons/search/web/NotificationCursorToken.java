package fr.uca.dons.search.web;

import fr.uca.dons.search.application.NotificationCursor;
import fr.uca.dons.shared.PageDirection;
import fr.uca.dons.shared.web.CursorTokens;
import java.util.List;

/**
 * The text form of a notification cursor in a page link: the instant, the listing id and the search
 * id of the edge notification, so that the link stays a position after that notification is gone.
 */
final class NotificationCursorToken {

  private NotificationCursorToken() {}

  /** The direction is not in the token: the query parameter that carries it names it. */
  static String write(NotificationCursor cursor) {
    return CursorTokens.write(cursor.createdAt(), cursor.listingId(), cursor.searchId());
  }

  /** The cursor of a page query, or none for the first page. */
  static NotificationCursor read(String after, String before) {
    return CursorTokens.read(after, before, NotificationCursorToken::read);
  }

  /** Refuses with 400 a token that this class did not write. */
  private static NotificationCursor read(String token, PageDirection direction) {
    List<String> parts = CursorTokens.read(token, 3);
    return new NotificationCursor(
        CursorTokens.instant(parts.get(0)),
        CursorTokens.id(parts.get(1)),
        CursorTokens.id(parts.get(2)),
        direction);
  }
}
