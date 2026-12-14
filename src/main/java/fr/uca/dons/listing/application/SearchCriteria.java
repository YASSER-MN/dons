package fr.uca.dons.listing.application;

import fr.uca.dons.listing.domain.Condition;
import fr.uca.dons.listing.domain.Delivery;
import fr.uca.dons.listing.domain.Zone;
import java.util.List;

/** The filters of a search, combined with AND. A null filter and an empty list match every row. */
public record SearchCriteria(
    String text,
    Zone zone,
    Condition condition,
    Delivery delivery,
    List<String> keywords,
    Cursor cursor) {

  /** The longest search text, in UTF-16 units: the query and a saved search share it. */
  public static final int TEXT_MAX_LENGTH = 100;

  public SearchCriteria {
    keywords = List.copyOf(keywords);
  }
}
