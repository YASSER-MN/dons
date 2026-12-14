package fr.uca.dons.search.application;

import fr.uca.dons.search.domain.SavedSearch;
import java.util.Optional;
import java.util.UUID;

public interface SavedSearchRepository {

  /**
   * Stores a new search, whose version is null, or updates one whose version is current, and
   * returns it with its next version; a version that is not current throws {@link
   * org.springframework.dao.OptimisticLockingFailureException}.
   */
  SavedSearch save(SavedSearch search);

  Optional<SavedSearch> find(UUID searchId);

  /**
   * Deletes the search and its keywords when its version is current; otherwise throws {@link
   * org.springframework.dao.OptimisticLockingFailureException}.
   */
  void delete(SavedSearch search);

  /**
   * One page of the searches of the owner, newest first, after or before the cursor, or the first
   * page when the cursor is null.
   */
  SearchPage list(UUID ownerId, SearchCursor cursor, int size);
}
