package fr.uca.dons.search.application;

import fr.uca.dons.search.domain.SavedSearch;
import java.util.List;

/** One page of saved searches, newest first, and whether searches follow and precede it. */
public record SearchPage(List<SavedSearch> searches, boolean hasNext, boolean hasPrevious) {

  public SearchPage {
    searches = List.copyOf(searches);
  }
}
