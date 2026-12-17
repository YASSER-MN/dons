package fr.uca.dons;

import static fr.uca.dons.shared.web.Pagination.PAGE_SIZE;
import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.listing.application.ListingRepository;
import fr.uca.dons.listing.application.ListingSearch;
import fr.uca.dons.listing.application.SearchCriteria;
import fr.uca.dons.messaging.application.ConversationRepository;
import fr.uca.dons.messaging.application.MessageRepository;
import fr.uca.dons.search.application.NotificationRepository;
import fr.uca.dons.search.application.SavedSearchRepository;
import fr.uca.dons.social.application.FavoriteRepository;
import fr.uca.dons.social.application.LotRepository;
import fr.uca.dons.social.application.LotService;
import fr.uca.dons.support.GeneratedRows;
import fr.uca.dons.support.QueryPlans;
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan.Filter;
import org.springframework.stereotype.Repository;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.transaction.AfterTransaction;

/** Reads the plan of the real queries: no public interface shows which index a query uses. */
@DataJdbcTest(includeFilters = @Filter(Repository.class))
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Tag("postgres")
class IndexUseTest {

  /** The limit that {@code LotService} gives to {@code findOffersOf}; its constant is private. */
  private static final int MAX_OFFERS = 10;

  private final QueryPlans plans;
  private final ListingRepository listings;
  private final ListingSearch search;
  private final FavoriteRepository favorites;
  private final SavedSearchRepository searches;
  private final NotificationRepository notifications;
  private final LotRepository lots;
  private final ConversationRepository conversations;
  private final MessageRepository messages;

  IndexUseTest(
      @Autowired QueryPlans plans,
      @Autowired ListingRepository listings,
      @Autowired ListingSearch search,
      @Autowired FavoriteRepository favorites,
      @Autowired SavedSearchRepository searches,
      @Autowired NotificationRepository notifications,
      @Autowired LotRepository lots,
      @Autowired ConversationRepository conversations,
      @Autowired MessageRepository messages) {
    this.plans = plans;
    this.listings = listings;
    this.search = search;
    this.favorites = favorites;
    this.searches = searches;
    this.notifications = notifications;
    this.lots = lots;
    this.conversations = conversations;
    this.messages = messages;
  }

  @BeforeEach
  void insertRows() {
    GeneratedRows.insert(plans);
  }

  /** The rollback leaves the dead rows on disk, and their pages count in the next plans. */
  @AfterTransaction
  void removeTheDeadRows() {
    plans.execute("vacuum analyze");
  }

  @Test
  void readsTheAvailableListingsOfADonorByTheirIndex() {
    String plan =
        plans.of(
            () -> listings.findAvailable(GeneratedRows.FIRST_ID, LotService.MAX_CHOSEN_LISTINGS));

    assertThat(plan).containsPattern(useOf("listings_available_of_donor"));
  }

  @Test
  void searchesATextByTheTitleAndDescriptionIndexes() {
    String plan = plans.of(() -> search.find(criteria(GeneratedRows.RARE_TEXT), PAGE_SIZE));

    assertThat(plan)
        .containsPattern(useOf("listings_title_text"))
        .containsPattern(useOf("listings_description_text"));
  }

  @Test
  void readsTheNewestListingsByTheirIndex() {
    String plan = plans.of(() -> search.find(criteria(null), PAGE_SIZE));

    assertThat(plan).containsPattern(useOf("listings_published"));
  }

  @Test
  void findsAKeywordByItsIndex() {
    String plan = plans.of(() -> search.isKeywordOfALiveListing(GeneratedRows.KEYWORD));

    assertThat(plan).containsPattern(useOf("listing_keywords_keyword"));
  }

  @Test
  void readsTheFavoritesOfAUserByTheirIndex() {
    String plan = plans.of(() -> favorites.list(GeneratedRows.FIRST_ID, null, PAGE_SIZE));

    assertThat(plan).containsPattern(useOf("favorites_added"));
  }

  @Test
  void readsTheSavedSearchesOfAnOwnerByTheirIndex() {
    String plan = plans.of(() -> searches.list(GeneratedRows.FIRST_ID, null, PAGE_SIZE));

    assertThat(plan).containsPattern(useOf("saved_searches_created"));
  }

  @Test
  void readsTheNotificationsOfAnOwnerWithSavedSearchesByTheirIndex() {
    String plan = plans.of(() -> notifications.list(GeneratedRows.FIRST_ID, null, PAGE_SIZE));

    assertThat(plan).containsPattern(useOf("notifications_created"));
  }

  @Test
  void readsTheLotsOfAUserByTheCreatorAndDonorIndexes() {
    String plan = plans.of(() -> lots.list(GeneratedRows.FIRST_ID, null, PAGE_SIZE));

    assertThat(plan)
        .containsPattern(useOf("lots_created_by"))
        .containsPattern(useOf("lots_of_donor"));
  }

  @Test
  void readsTheOffersOfAListingByTheirIndex() {
    String plan = plans.of(() -> lots.findOffersOf(GeneratedRows.FIRST_ID, MAX_OFFERS));

    assertThat(plan).containsPattern(useOf("lot_items_listing"));
  }

  @Test
  void readsTheConversationsOfAUserByTheDonorAndTakerIndexes() {
    String plan = plans.of(() -> conversations.list(GeneratedRows.FIRST_ID, null, PAGE_SIZE));

    assertThat(plan)
        .containsPattern(useOf("conversations_of_donor"))
        .containsPattern(useOf("conversations_of_taker"));
  }

  @Test
  void readsTheMessagesOfAConversationByTheirIndex() {
    String plan = plans.of(() -> messages.list(GeneratedRows.FIRST_ID, null, PAGE_SIZE));

    assertThat(plan).containsPattern(useOf("messages_of_conversation"));
  }

  private static SearchCriteria criteria(String text) {
    return new SearchCriteria(text, null, null, null, List.of(), null);
  }

  /** An index scan names its index after "using", a bitmap index scan after "on". */
  private static String useOf(String index) {
    return "Scan (Backward )?(using|on) " + index + "\\b";
  }

  @TestConfiguration
  static class Plans {

    @Bean
    QueryPlans queryPlans(DataSource dataSource) {
      return new QueryPlans(dataSource);
    }
  }
}
