package fr.uca.dons.search.application;

import fr.uca.dons.search.domain.SavedSearch;
import fr.uca.dons.support.TestSearches;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Commits another write of the search {@link TestSearches#RACED_SEARCH_ID} between the read of a
 * request and its save or delete, as a second request would.
 */
public class ConcurrentSearchWrite implements BeanPostProcessor {

  private static final UUID RACED = UUID.fromString(TestSearches.RACED_SEARCH_ID);

  private final ObjectProvider<PlatformTransactionManager> transactions;

  // A provider: a manager taken here would be created before the other post-processors exist.
  ConcurrentSearchWrite(ObjectProvider<PlatformTransactionManager> transactions) {
    this.transactions = transactions;
  }

  @Override
  public Object postProcessAfterInitialization(Object bean, String beanName) {
    if (bean instanceof SavedSearchRepository stored) {
      return new WriteBefore(stored, transactions);
    }
    return bean;
  }

  private record WriteBefore(
      SavedSearchRepository stored, ObjectProvider<PlatformTransactionManager> transactions)
      implements SavedSearchRepository {

    @Override
    public SavedSearch save(SavedSearch search) {
      writeFirst(search);
      return stored.save(search);
    }

    @Override
    public void delete(SavedSearch search) {
      writeFirst(search);
      stored.delete(search);
    }

    @Override
    public Optional<SavedSearch> find(UUID searchId) {
      return stored.find(searchId);
    }

    @Override
    public SearchPage list(UUID ownerId, SearchCursor cursor, int size) {
      return stored.list(ownerId, cursor, size);
    }

    /** Its own transaction commits before the write of the request reads the version. */
    private void writeFirst(SavedSearch search) {
      if (search.id().equals(RACED)) {
        TransactionTemplate other = new TransactionTemplate(transactions.getObject());
        other.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        other.executeWithoutResult(status -> stored.save(stored.find(search.id()).orElseThrow()));
      }
    }
  }
}
