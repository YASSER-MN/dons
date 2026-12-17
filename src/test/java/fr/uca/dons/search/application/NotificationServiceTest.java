package fr.uca.dons.search.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import fr.uca.dons.listing.domain.Listing;
import fr.uca.dons.search.domain.Notification;
import fr.uca.dons.search.domain.SavedSearch;
import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestSearches;
import fr.uca.dons.support.TestUsers;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class NotificationServiceTest {

  private static final Instant CREATED_AT = Instant.parse("2026-12-01T10:00:00Z");

  private static final UUID OWNER = UUID.fromString(TestUsers.CAMILLE_ID);
  private static final UUID SEARCH = UUID.fromString(TestSearches.CAMILLE_SEARCH_ID);
  private static final UUID LISTING = UUID.fromString(TestListings.LAMP_ID);

  private static final Notification STORED =
      new Notification(SEARCH, LISTING, "Lampe de bureau", CREATED_AT, CREATED_AT);

  private final NotificationService service =
      new NotificationService(
          new OneNotification(),
          new SavedSearchService(new NoSavedSearch(), Clock.systemUTC()),
          true);

  private final CurrentUser owner = () -> OWNER;
  private final CurrentUser anotherUser = () -> UUID.fromString(TestUsers.DOMINIQUE_ID);

  @Test
  void findsANotificationOfItsOwner() {
    assertThat(service.find(owner, OWNER, SEARCH, LISTING)).isEqualTo(STORED);
  }

  @Test
  void hidesANotificationFromAnotherUser() {
    assertThatThrownBy(() -> service.find(anotherUser, OWNER, SEARCH, LISTING))
        .isInstanceOf(NotOwnedOrUnknown.class);
  }

  @Test
  void refusesANotificationThatIsNotStored() {
    UUID unknown = UUID.fromString(TestListings.NO_SUCH_ID);

    assertThatThrownBy(() -> service.find(owner, OWNER, SEARCH, unknown))
        .isInstanceOf(NotOwnedOrUnknown.class);
  }

  private static final class OneNotification implements NotificationRepository {

    @Override
    public Optional<Notification> find(UUID ownerId, UUID searchId, UUID listingId) {
      return Optional.of(STORED)
          .filter(stored -> ownerId.equals(OWNER))
          .filter(stored -> stored.searchId().equals(searchId))
          .filter(stored -> stored.listingId().equals(listingId));
    }

    @Override
    public void insertMatches(Listing listing) {
      throw new AssertionError("A read stores no notification.");
    }

    @Override
    public NotificationPage list(UUID ownerId, NotificationCursor cursor, int size) {
      throw new AssertionError("The read of one notification lists none.");
    }
  }

  private static final class NoSavedSearch implements SavedSearchRepository {

    @Override
    public SavedSearch save(SavedSearch search) {
      throw new AssertionError("A read saves no search.");
    }

    @Override
    public Optional<SavedSearch> find(UUID searchId) {
      throw new AssertionError("The read of a notification does not read its search.");
    }

    @Override
    public void delete(SavedSearch search) {
      throw new AssertionError("A read deletes no search.");
    }

    @Override
    public SearchPage list(UUID ownerId, SearchCursor cursor, int size) {
      throw new AssertionError("The read of a notification lists no search.");
    }
  }
}
