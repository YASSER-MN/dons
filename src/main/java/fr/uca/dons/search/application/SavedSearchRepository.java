package fr.uca.dons.search.application;

import fr.uca.dons.search.domain.SavedSearch;
import java.util.Optional;
import java.util.UUID;

public interface SavedSearchRepository {

  /** Stores a new search, whose version is null, and returns it with its first version. */
  SavedSearch save(SavedSearch search);

  Optional<SavedSearch> find(UUID searchId);

  /**
   * One page of the searches of the owner, newest first, after or before the cursor, or the first
   * page when the cursor is null.
   */
  SearchPage list(UUID ownerId, SearchCursor cursor, int size);
}
