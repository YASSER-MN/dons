package fr.uca.dons.social.web;

import fr.uca.dons.shared.PageDirection;
import fr.uca.dons.shared.web.CursorTokens;
import fr.uca.dons.social.application.LotCursor;
import java.util.List;

/**
 * The text form of a lot cursor in a page link: the instant and the id of the edge lot, so that the
 * link stays a position after that lot is deleted.
 */
final class LotCursorToken {

  private LotCursorToken() {}

  /** The direction is not in the token: the query parameter that carries it names it. */
  static String write(LotCursor cursor) {
    return CursorTokens.write(cursor.createdAt(), cursor.id());
  }

  /** The cursor of a page query, or none for the first page. */
  static LotCursor read(String after, String before) {
    return CursorTokens.read(after, before, LotCursorToken::read);
  }

  /** Refuses with 400 a token that this class did not write. */
  private static LotCursor read(String token, PageDirection direction) {
    List<String> parts = CursorTokens.read(token, 2);
    return new LotCursor(
        CursorTokens.instant(parts.get(0)), CursorTokens.id(parts.get(1)), direction);
  }
}
