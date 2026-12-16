package fr.uca.dons.shared.web;

import fr.uca.dons.shared.PageDirection;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.BinaryOperator;
import java.util.function.Function;

/** The addresses of the pages of a list, each with its cursor in one query parameter. */
public final class PageLinks {

  private PageLinks() {}

  /**
   * The address of the page of a cursor, from a link builder that takes the values of {@code after}
   * and {@code before}. An absent cursor adds no query parameter, so the first page is the
   * collection itself.
   */
  public static <C> String addressOf(
      C cursor,
      Function<C, PageDirection> directionOf,
      Function<C, String> tokenOf,
      BinaryOperator<String> addressOfAfterAndBefore) {
    if (cursor == null) {
      return addressOfAfterAndBefore.apply(null, null);
    }
    String token = tokenOf.apply(cursor);
    return directionOf.apply(cursor) == PageDirection.AFTER
        ? addressOfAfterAndBefore.apply(token, null)
        : addressOfAfterAndBefore.apply(null, token);
  }

  /** The pages beside a page: one ends before its first item, the other starts after its last. */
  public static <T> Pagination beside(
      List<T> items,
      boolean hasNext,
      boolean hasPrevious,
      BiFunction<T, PageDirection, String> addressFrom) {
    List<String> prev =
        hasPrevious
            ? List.of(addressFrom.apply(items.getFirst(), PageDirection.BEFORE))
            : List.of();
    List<String> next =
        hasNext ? List.of(addressFrom.apply(items.getLast(), PageDirection.AFTER)) : List.of();
    return Pagination.of(prev, next);
  }
}
