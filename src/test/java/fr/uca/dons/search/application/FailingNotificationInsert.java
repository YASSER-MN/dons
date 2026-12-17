package fr.uca.dons.search.application;

import fr.uca.dons.listing.domain.Listing;
import fr.uca.dons.search.domain.Notification;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.dao.DataAccessResourceFailureException;

/** Makes each insert of notifications fail, as a lost database connection would. */
public class FailingNotificationInsert implements BeanPostProcessor {

  @Override
  public Object postProcessAfterInitialization(Object bean, String beanName) {
    if (bean instanceof NotificationRepository stored) {
      return new FailingInsert(stored);
    }
    return bean;
  }

  private record FailingInsert(NotificationRepository stored) implements NotificationRepository {

    @Override
    public void insertMatches(Listing listing) {
      throw new DataAccessResourceFailureException("The insert of notifications fails.");
    }

    @Override
    public NotificationPage list(UUID ownerId, NotificationCursor cursor, int size) {
      return stored.list(ownerId, cursor, size);
    }

    @Override
    public Optional<Notification> find(UUID ownerId, UUID searchId, UUID listingId) {
      return stored.find(ownerId, searchId, listingId);
    }
  }
}
