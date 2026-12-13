package fr.uca.dons.shared;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

/** A page cut from a keyset read of one row more than its size, in display order. */
public record KeysetPage<T>(List<T> items, boolean hasNext, boolean hasPrevious) {

  /**
   * The rows come in reading order, which is the reverse of the display order for {@link
   * PageDirection#BEFORE}. The other side is asked only when a cursor is given and the page has an
   * edge: a first page has nothing before it, and an empty page has no edge to link from.
   */
  public static <T> KeysetPage<T> of(
      List<T> rows,
      int size,
      boolean cursorGiven,
      PageDirection direction,
      Predicate<List<T>> moreOnTheOtherSide) {
    boolean moreInReadingOrder = rows.size() > size;
    List<T> page = new ArrayList<>(rows.subList(0, Math.min(size, rows.size())));
    if (direction == PageDirection.BEFORE) {
      Collections.reverse(page);
    }
    boolean otherSide = cursorGiven && !page.isEmpty() && moreOnTheOtherSide.test(page);
    return direction == PageDirection.BEFORE
        ? new KeysetPage<>(List.copyOf(page), otherSide, moreInReadingOrder)
        : new KeysetPage<>(List.copyOf(page), moreInReadingOrder, otherSide);
  }
}
