package fr.uca.dons.search.persistence;

import fr.uca.dons.listing.domain.Listing;
import fr.uca.dons.search.application.NotificationCursor;
import fr.uca.dons.search.application.NotificationPage;
import fr.uca.dons.search.application.NotificationRepository;
import fr.uca.dons.search.domain.Notification;
import fr.uca.dons.shared.KeysetPage;
import fr.uca.dons.shared.PageDirection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcNotificationRepository implements NotificationRepository {

  private final JdbcClient jdbc;

  JdbcNotificationRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  /**
   * The text matches as the listing search reads it, a part of the title or the description in any
   * case, with no character of the text read as a pattern. Every keyword of the search must be one
   * of the listing.
   */
  @Override
  public void insertMatches(Listing listing) {
    List<String> keywords = listing.keywords().slugs();
    JdbcClient.StatementSpec statement =
        jdbc.sql(insertQuery(!keywords.isEmpty()))
            .param("listingId", listing.id())
            .param("donorId", listing.donorId())
            .param("publishedAt", listing.publishedAt().atOffset(ZoneOffset.UTC))
            .param("title", listing.title())
            .param("description", listing.description())
            .param("zone", listing.zone().code())
            .param("condition", listing.condition().code())
            .param("delivery", listing.delivery().code());
    if (!keywords.isEmpty()) {
      statement = statement.param("keywords", keywords);
    }
    statement.update();
  }

  private static String insertQuery(boolean listingHasKeywords) {
    // An empty IN list is invalid SQL.
    String foreignKeyword = listingHasKeywords ? " AND k.keyword NOT IN (:keywords)" : "";
    return """
    INSERT INTO notifications (search_id, listing_id, created_at)
    SELECT s.id, :listingId, :publishedAt
    FROM saved_searches s
    WHERE s.notify
      AND s.owner_id <> :donorId
      AND (s.text IS NULL
        OR position(lower(s.text) IN lower(:title)) > 0
        OR position(lower(s.text) IN lower(:description)) > 0)
      AND (s.zone IS NULL OR s.zone = :zone)
      AND (s.item_condition IS NULL OR s.item_condition = :condition)
      AND (s.delivery IS NULL OR s.delivery = :delivery)
      AND NOT EXISTS (SELECT 1 FROM saved_search_keywords k WHERE k.search_id = s.id\
    """
        + foreignKeyword
        + ")";
  }

  @Override
  public NotificationPage list(UUID ownerId, NotificationCursor cursor, int size) {
    PageDirection direction = cursor == null ? PageDirection.AFTER : cursor.direction();
    boolean backwards = direction == PageDirection.BEFORE;
    KeysetPage<Notification> page =
        KeysetPage.of(
            rows(ownerId, cursor, backwards, size),
            size,
            cursor != null,
            direction,
            edge -> notificationOnTheOtherSide(ownerId, edge, backwards));
    return new NotificationPage(page.items(), page.hasNext(), page.hasPrevious());
  }

  /** One notification more than the page, so that the extra one tells whether a page follows. */
  private List<Notification> rows(
      UUID ownerId, NotificationCursor cursor, boolean backwards, int size) {
    String edge = cursor == null ? "" : " AND " + keyset(backwards ? ">" : "<");
    String order = backwards ? " ASC" : " DESC";
    JdbcClient.StatementSpec statement =
        jdbc.sql(
                """
                SELECT n.search_id, n.listing_id, l.title, n.created_at, l.updated_at
                FROM notifications n
                JOIN saved_searches s ON s.id = n.search_id
                JOIN listings l ON l.id = n.listing_id
                WHERE s.owner_id = :ownerId AND l.deleted_at IS NULL\
                """
                    + edge
                    + " ORDER BY n.created_at"
                    + order
                    + ", n.listing_id"
                    + order
                    + ", n.search_id"
                    + order
                    + " LIMIT :limit")
            .param("ownerId", ownerId)
            .param("limit", size + 1);
    if (cursor != null) {
      statement =
          statement
              .param("createdAt", cursor.createdAt().atOffset(ZoneOffset.UTC))
              .param("listingId", cursor.listingId())
              .param("searchId", cursor.searchId());
    }
    return statement.query((result, row) -> notification(result)).list();
  }

  @Override
  public Optional<Notification> find(UUID ownerId, UUID searchId, UUID listingId) {
    return jdbc.sql(
            """
            SELECT n.search_id, n.listing_id, l.title, n.created_at, l.updated_at
            FROM notifications n
            JOIN saved_searches s ON s.id = n.search_id
            JOIN listings l ON l.id = n.listing_id
            WHERE s.owner_id = :ownerId AND n.search_id = :searchId
              AND n.listing_id = :listingId AND l.deleted_at IS NULL
            """)
        .param("ownerId", ownerId)
        .param("searchId", searchId)
        .param("listingId", listingId)
        .query((result, row) -> notification(result))
        .optional();
  }

  private boolean notificationOnTheOtherSide(
      UUID ownerId, List<Notification> page, boolean backwards) {
    Notification edge = backwards ? page.getLast() : page.getFirst();
    return jdbc.sql(
            """
            SELECT EXISTS (SELECT 1 FROM notifications n
            JOIN saved_searches s ON s.id = n.search_id
            JOIN listings l ON l.id = n.listing_id
            WHERE s.owner_id = :ownerId AND l.deleted_at IS NULL AND \
            """
                + keyset(backwards ? "<" : ">")
                + ")")
        .param("ownerId", ownerId)
        .param("createdAt", edge.createdAt().atOffset(ZoneOffset.UTC))
        .param("listingId", edge.listingId())
        .param("searchId", edge.searchId())
        .query(Boolean.class)
        .single();
  }

  /**
   * The expanded form of the comparison of the key (created_at, listing_id, search_id) with the
   * values of the cursor, so a gone edge notification is still a position.
   */
  private static String keyset(String comparison) {
    return "(n.created_at "
        + comparison
        + " :createdAt OR (n.created_at = :createdAt AND (n.listing_id "
        + comparison
        + " :listingId OR (n.listing_id = :listingId AND n.search_id "
        + comparison
        + " :searchId))))";
  }

  private static Notification notification(ResultSet result) throws SQLException {
    return new Notification(
        result.getObject("search_id", UUID.class),
        result.getObject("listing_id", UUID.class),
        result.getString("title"),
        result.getObject("created_at", OffsetDateTime.class).toInstant(),
        result.getObject("updated_at", OffsetDateTime.class).toInstant());
  }
}
