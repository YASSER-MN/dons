package fr.uca.dons.search.application;

import fr.uca.dons.search.domain.Filters;
import fr.uca.dons.search.domain.SavedSearch;
import fr.uca.dons.shared.CurrentUser;
import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SavedSearchService {

  private final SavedSearchRepository searches;
  private final Clock clock;

  SavedSearchService(SavedSearchRepository searches, Clock clock) {
    this.searches = searches;
    this.clock = clock;
  }

  @Transactional
  public SavedSearch save(CurrentUser user, UUID ownerId, Filters filters, boolean notifies) {
    requireOwner(user, ownerId);
    return searches.save(
        new SavedSearch(UUID.randomUUID(), ownerId, filters, notifies, clock.instant(), null));
  }

  @Transactional(readOnly = true)
  public SearchPage list(CurrentUser user, UUID ownerId, SearchCursor cursor, int size) {
    requireOwner(user, ownerId);
    return searches.list(ownerId, cursor, size);
  }

  @Transactional(readOnly = true)
  public SavedSearch find(CurrentUser user, UUID ownerId, UUID searchId) {
    requireOwner(user, ownerId);
    return searches
        .find(searchId)
        .filter(search -> search.ownerId().equals(ownerId))
        .orElseThrow(SearchNotFound::new);
  }

  /** Only the owner reaches a saved search; another user sees none, not even that it exists. */
  private static void requireOwner(CurrentUser user, UUID ownerId) {
    if (!ownerId.equals(user.id())) {
      throw new SearchNotFound();
    }
  }
}
