package fr.uca.dons.search.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.listing.application.ListingRepository;
import fr.uca.dons.listing.application.ListingSearch;
import fr.uca.dons.listing.application.SearchCriteria;
import fr.uca.dons.listing.domain.Condition;
import fr.uca.dons.listing.domain.Delivery;
import fr.uca.dons.listing.domain.Keywords;
import fr.uca.dons.listing.domain.Listing;
import fr.uca.dons.listing.domain.Zone;
import fr.uca.dons.search.application.NotificationRepository;
import fr.uca.dons.search.application.SavedSearchRepository;
import fr.uca.dons.search.domain.Filters;
import fr.uca.dons.search.domain.SavedSearch;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestUsers;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Over random listings and saved searches, a publication notifies exactly the searches whose
 * listing search finds the new listing: both read the filters with one meaning. The transaction of
 * the test removes every row that it writes.
 */
@DataJdbcTest
// The database of the test profile, in PostgreSQL mode, not the default embedded one.
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import({
  JdbcNotificationRepository.class,
  JdbcSavedSearchRepository.class,
  NotificationMatchingPropertyTest.ListingPersistence.class
})
class NotificationMatchingPropertyTest {

  /** The repositories of the listings are package-private in their own package. */
  @TestConfiguration
  @ComponentScan("fr.uca.dons.listing.persistence")
  static class ListingPersistence {}

  private static final long SEED = 20261215L;
  private static final int LISTING_COUNT = 40;
  private static final int SEARCH_COUNT = 60;

  // More than every listing and every notification that the shared database can hold.
  private static final int EVERY_ROW = 100_000;

  private static final UUID DONOR = UUID.fromString(TestUsers.DOMINIQUE_ID);
  private static final UUID OWNER = UUID.fromString(TestUsers.CAMILLE_ID);
  private static final Instant FIRST_PUBLICATION = Instant.parse("2026-12-15T08:00:00Z");

  /** Words with accents, mixed case and the characters that a LIKE pattern treats apart. */
  private static final List<String> WORDS =
      List.of("Vélo", "LAMPE", "table", "Étagère", "100%", "pot_12", "30\\40", "chaise", "a_b%c");

  private static final List<String> KEYWORDS = List.of("velo", "lampe", "bois", "jardin");

  private final NotificationRepository notifications;
  private final SavedSearchRepository searches;
  private final ListingRepository listings;
  private final ListingSearch listingSearch;
  private final Random random = new Random(SEED);

  NotificationMatchingPropertyTest(
      @Autowired NotificationRepository notifications,
      @Autowired SavedSearchRepository searches,
      @Autowired ListingRepository listings,
      @Autowired ListingSearch listingSearch) {
    this.notifications = notifications;
    this.searches = searches;
    this.listings = listings;
    this.listingSearch = listingSearch;
  }

  private record Match(UUID searchId, UUID listingId) {}

  @Test
  @Req("F-07")
  void matchingEqualsSearch() {
    List<SavedSearch> saved = new ArrayList<>();
    for (int index = 0; index < SEARCH_COUNT; index++) {
      saved.add(searches.save(randomSearch()));
    }
    List<Listing> published = new ArrayList<>();
    for (int index = 0; index < LISTING_COUNT; index++) {
      published.add(listings.save(randomListing(FIRST_PUBLICATION.plusSeconds(index))));
    }
    Set<UUID> listingIds = published.stream().map(Listing::id).collect(Collectors.toSet());
    Set<UUID> searchIds = saved.stream().map(SavedSearch::id).collect(Collectors.toSet());
    Set<Match> expected = new HashSet<>();
    for (SavedSearch search : saved) {
      listingSearch.find(criteria(search.filters()), EVERY_ROW).listings().stream()
          .map(Listing::id)
          .filter(listingIds::contains)
          .forEach(id -> expected.add(new Match(search.id(), id)));
    }

    published.forEach(notifications::insertMatches);

    Set<Match> notified =
        notifications.list(OWNER, null, EVERY_ROW).notifications().stream()
            .filter(notification -> searchIds.contains(notification.searchId()))
            .map(notification -> new Match(notification.searchId(), notification.listingId()))
            .collect(Collectors.toSet());
    assertThat(expected).isNotEmpty().hasSizeLessThan(SEARCH_COUNT * LISTING_COUNT);
    assertThat(notified).isEqualTo(expected);
  }

  private static SearchCriteria criteria(Filters filters) {
    return new SearchCriteria(
        filters.text(),
        filters.zone(),
        filters.condition(),
        filters.delivery(),
        filters.keywords().slugs(),
        null);
  }

  private SavedSearch randomSearch() {
    Filters filters =
        new Filters(
            random.nextInt(3) == 0 ? null : randomFragment(),
            random.nextBoolean() ? null : pick(Zone.values()),
            random.nextBoolean() ? null : pick(Condition.values()),
            random.nextBoolean() ? null : pick(Delivery.values()),
            randomKeywords(2));
    return new SavedSearch(UUID.randomUUID(), OWNER, filters, true, FIRST_PUBLICATION, null);
  }

  private Listing randomListing(Instant publishedAt) {
    return new Listing(
        UUID.randomUUID(),
        DONOR,
        randomWords(2),
        randomWords(3),
        pick(Condition.values()),
        pick(Zone.values()),
        pick(Delivery.values()),
        randomKeywords(3),
        publishedAt,
        publishedAt,
        false,
        null,
        null);
  }

  /** A part of one word, in its own case, in upper case or in lower case. */
  private String randomFragment() {
    String word = WORDS.get(random.nextInt(WORDS.size()));
    int start = random.nextInt(word.length());
    String fragment = word.substring(start, start + 1 + random.nextInt(word.length() - start));
    return switch (random.nextInt(3)) {
      case 0 -> fragment.toUpperCase(Locale.ROOT);
      case 1 -> fragment.toLowerCase(Locale.ROOT);
      default -> fragment;
    };
  }

  private String randomWords(int count) {
    List<String> words = new ArrayList<>();
    for (int index = 0; index < count; index++) {
      words.add(WORDS.get(random.nextInt(WORDS.size())));
    }
    return String.join(" ", words);
  }

  /** Up to {@code most} distinct keywords. */
  private Keywords randomKeywords(int most) {
    List<String> shuffled = new ArrayList<>(KEYWORDS);
    Collections.shuffle(shuffled, random);
    return new Keywords(shuffled.subList(0, random.nextInt(most + 1)));
  }

  private <T> T pick(T[] values) {
    return values[random.nextInt(values.length)];
  }
}
