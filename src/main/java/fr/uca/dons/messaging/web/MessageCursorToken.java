package fr.uca.dons.messaging.web;

import fr.uca.dons.messaging.application.MessageCursor;
import fr.uca.dons.shared.PageDirection;
import fr.uca.dons.shared.web.CursorTokens;
import java.util.List;

final class MessageCursorToken {

  private MessageCursorToken() {}

  /** The direction is not in the token: the query parameter that carries it names it. */
  static String write(MessageCursor cursor) {
    return CursorTokens.write(cursor.createdAt(), cursor.id());
  }

  /** The cursor of a page query, or none for the first page. */
  static MessageCursor read(String after, String before) {
    return CursorTokens.read(after, before, MessageCursorToken::read);
  }

  /** Refuses with 400 a token that this class did not write. */
  private static MessageCursor read(String token, PageDirection direction) {
    List<String> parts = CursorTokens.read(token, 2);
    return new MessageCursor(
        CursorTokens.instant(parts.get(0)), CursorTokens.id(parts.get(1)), direction);
  }
}
