package fr.uca.dons.social.web;

import fr.uca.dons.shared.PageDirection;
import fr.uca.dons.shared.web.CursorTokens;
import fr.uca.dons.social.application.FavoriteCursor;
import java.util.List;

/**
 * The text form of a favourite cursor in a page link: the instant and the listing id of the edge
 * favourite, so that the link stays a position after that favourite is removed.
 */
final class FavoriteCursorToken {

  private FavoriteCursorToken() {}

  /** The direction is not in the token: the query parameter that carries it names it. */
  static String write(FavoriteCursor cursor) {
    return CursorTokens.write(cursor.addedAt(), cursor.listingId());
  }

  /** The cursor of a page query, or none for the first page. */
  static FavoriteCursor read(String after, String before) {
    return CursorTokens.read(after, before, FavoriteCursorToken::read);
  }

  /** Refuses with 400 a token that this class did not write. */
  static FavoriteCursor read(String token, PageDirection direction) {
    List<String> parts = CursorTokens.read(token, 2);
    return new FavoriteCursor(
        CursorTokens.instant(parts.get(0)), CursorTokens.id(parts.get(1)), direction);
  }
}
