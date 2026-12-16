package fr.uca.dons.search.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.listing.domain.Condition;
import fr.uca.dons.listing.domain.Delivery;
import fr.uca.dons.listing.domain.Keywords;
import fr.uca.dons.listing.domain.Listing;
import fr.uca.dons.listing.domain.Zone;
import fr.uca.dons.search.application.NotificationCursor;
import fr.uca.dons.search.application.NotificationPage;
import fr.uca.dons.search.application.NotificationRepository;
import fr.uca.dons.search.application.SavedSearchRepository;
import fr.uca.dons.search.domain.Filters;
import fr.uca.dons.search.domain.Notification;
import fr.uca.dons.search.domain.SavedSearch;
import fr.uca.dons.shared.PageDirection;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestNotifications;
import fr.uca.dons.support.TestUsers;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/** The transaction of each test removes the searches and the notifications that it writes. */
@DataJdbcTest
// The database of the test profile, in PostgreSQL mode, not the default embedded one.
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import({JdbcNotificationRepository.class, JdbcSavedSearchRepository.class})
class JdbcNotificationRepositoryTest {

  private static final UUID CAMILLE = UUID.fromString(TestUsers.CAMILLE_ID);
  private static final UUID DOMINIQUE = UUID.fromString(TestUsers.DOMINIQUE_ID);
  private static final int EVERY_ROW = 100;
  private static final Instant CREATED_AT = Instant.parse("2026-12-15T10:00:00Z");
  private static final Instant PUBLISHED_AT = Instant.parse("2026-03-02T09:15:00Z");
  private static final Instant UPDATED_AT = Instant.parse("2026-03-04T18:40:00Z");

  /** The values of the fixture listing {@link TestListings#BICYCLE_ID}, a listing of camille. */
  private static final Listing BICYCLE =
      new Listing(
          UUID.fromString(TestListings.BICYCLE_ID),
          CAMILLE,
          "Vélo de ville",
          "Un vélo de ville à trois vitesses, pneus neufs.",
          Condition.GOOD,
          Zone.PUY_DE_DOME,
          Delivery.HAND,
          new Keywords(List.of("velo", "cadre-acier", "ville")),
          PUBLISHED_AT,
          UPDATED_AT,
          false,
          null,
          0L);

  private static final Filters BICYCLE_IN_ITS_ZONE =
      new Filters("vélo", Zone.PUY_DE_DOME, null, null, new Keywords(List.of()));

  private final NotificationRepository notifications;
  private final SavedSearchRepository searches;

  JdbcNotificationRepositoryTest(
      @Autowired NotificationRepository notifications, @Autowired SavedSearchRepository searches) {
    this.notifications = notifications;
    this.searches = searches;
  }

  @Test
  @Req("F-07")
  void insertsNotificationForMatchingSearch() {
    UUID searchId = saveSearch(DOMINIQUE, BICYCLE_IN_ITS_ZONE, true);

    notifications.insertMatches(BICYCLE);

    assertThat(notifications.list(DOMINIQUE, null, EVERY_ROW).notifications())
        .contains(
            new Notification(searchId, BICYCLE.id(), BICYCLE.title(), PUBLISHED_AT, UPDATED_AT));
  }

  @Test
  @Req("F-08")
  void insertsNothingWhenNotifyIsOff() {
    UUID searchId = saveSearch(DOMINIQUE, BICYCLE_IN_ITS_ZONE, false);

    notifications.insertMatches(BICYCLE);

    assertThat(notifications.list(DOMINIQUE, null, EVERY_ROW).notifications())
        .extracting(Notification::searchId)
        .doesNotContain(searchId);
  }

  @Test
  void insertsNothingForOwnListing() {
    UUID searchId = saveSearch(CAMILLE, BICYCLE_IN_ITS_ZONE, true);

    notifications.insertMatches(BICYCLE);

    assertThat(notifications.list(CAMILLE, null, EVERY_ROW).notifications())
        .extracting(Notification::searchId)
        .doesNotContain(searchId);
  }

  /** A page of one ends between the two notifications of each tie. */
  @Test
  void keepsAStableOrderWhenNotificationsShareTheirInstant() {
    List<Notification> read = new ArrayList<>();
    NotificationPage page = notifications.list(DOMINIQUE, null, 1);
    read.addAll(page.notifications());
    while (page.hasNext()) {
      Notification edge = page.notifications().getLast();
      page =
          notifications.list(
              DOMINIQUE,
              new NotificationCursor(
                  edge.createdAt(), edge.listingId(), edge.searchId(), PageDirection.AFTER),
              1);
      read.addAll(page.notifications());
    }

    assertThat(read)
        .extracting(notification ->
            new TestNotifications.Key(
                notification.searchId().toString(), notification.listingId().toString()))
        .containsExactlyElementsOf(TestNotifications.OF_DOMINIQUE);
  }

  private UUID saveSearch(UUID ownerId, Filters filters, boolean notifies) {
    UUID id = UUID.randomUUID();
    searches.save(new SavedSearch(id, ownerId, filters, notifies, CREATED_AT, null));
    return id;
  }
}
