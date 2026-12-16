package fr.uca.dons.listing.application;

import fr.uca.dons.listing.domain.Listing;
import fr.uca.dons.support.TestListings;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Commits another write of the listing {@link TestListings#RACED_ID} between the read of a request
 * and its save, as a second request would.
 */
public class ConcurrentWrite implements BeanPostProcessor {

  private final ObjectProvider<PlatformTransactionManager> transactions;

  // A provider: a manager taken here would be created before the other post-processors exist.
  ConcurrentWrite(ObjectProvider<PlatformTransactionManager> transactions) {
    this.transactions = transactions;
  }

  @Override
  public Object postProcessAfterInitialization(Object bean, String beanName) {
    if (bean instanceof ListingRepository stored) {
      return new WriteBeforeSave(stored, transactions);
    }
    return bean;
  }

  private record WriteBeforeSave(
      ListingRepository stored, ObjectProvider<PlatformTransactionManager> transactions)
      implements ListingRepository {

    @Override
    public Listing save(Listing listing) {
      if (listing.id().equals(UUID.fromString(TestListings.RACED_ID))) {
        // Its own transaction commits before the save of the request reads the version.
        TransactionTemplate other = new TransactionTemplate(transactions.getObject());
        other.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        other.executeWithoutResult(
            status -> stored.save(stored.findById(listing.id()).orElseThrow()));
      }
      return stored.save(listing);
    }

    @Override
    public Optional<Listing> findById(UUID id) {
      return stored.findById(id);
    }

    @Override
    public List<AvailableListing> findAvailable(UUID donorId, int limit) {
      return stored.findAvailable(donorId, limit);
    }
  }
}
