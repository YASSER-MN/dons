package fr.uca.dons.search.web;

import fr.uca.dons.search.application.SearchCursor;
import fr.uca.dons.shared.PageDirection;
import fr.uca.dons.shared.web.CursorTokens;
import java.util.List;

/**
 * The text form of a saved-search cursor in a page link: the instant and the id of the edge search,
 * so that the link stays a position after that search is deleted.
 */
final class SearchCursorToken {

  private SearchCursorToken() {}

  /** The direction is not in the token: the query parameter that carries it names it. */
  static String write(SearchCursor cursor) {
    return CursorTokens.write(cursor.createdAt(), cursor.id());
  }

  /** The cursor of a page query, or none for the first page. */
  static SearchCursor read(String after, String before) {
    return CursorTokens.read(after, before, SearchCursorToken::read);
  }

  /** Refuses with 400 a token that this class did not write. */
  private static SearchCursor read(String token, PageDirection direction) {
    List<String> parts = CursorTokens.read(token, 2);
    return new SearchCursor(
        CursorTokens.instant(parts.get(0)), CursorTokens.id(parts.get(1)), direction);
  }
}
