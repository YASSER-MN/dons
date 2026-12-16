package fr.uca.dons.messaging.web;

import fr.uca.dons.messaging.application.ConversationCursor;
import fr.uca.dons.shared.PageDirection;
import fr.uca.dons.shared.web.CursorTokens;
import java.util.List;

/**
 * The text form of a conversation cursor in a page link: the instant of the last message and the id
 * of the edge conversation, so that the link stays a position after a new message moves it.
 */
final class ConversationCursorToken {

  private ConversationCursorToken() {}

  /** The direction is not in the token: the query parameter that carries it names it. */
  static String write(ConversationCursor cursor) {
    return CursorTokens.write(cursor.lastMessageAt(), cursor.id());
  }

  /** The cursor of a page query, or none for the first page. */
  static ConversationCursor read(String after, String before) {
    return CursorTokens.read(after, before, ConversationCursorToken::read);
  }

  /** Refuses with 400 a token that this class did not write. */
  private static ConversationCursor read(String token, PageDirection direction) {
    List<String> parts = CursorTokens.read(token, 2);
    return new ConversationCursor(
        CursorTokens.instant(parts.get(0)), CursorTokens.id(parts.get(1)), direction);
  }
}
