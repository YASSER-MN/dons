package fr.uca.dons.listing.persistence;

import fr.uca.dons.listing.application.Cursor;
import fr.uca.dons.listing.application.Cursor.Direction;
import fr.uca.dons.listing.application.ListingSearch;
import fr.uca.dons.listing.application.ResultPage;
import fr.uca.dons.listing.application.SearchCriteria;
import fr.uca.dons.listing.domain.Condition;
import fr.uca.dons.listing.domain.Delivery;
import fr.uca.dons.listing.domain.Keywords;
import fr.uca.dons.listing.domain.Listing;
import fr.uca.dons.listing.domain.Zone;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcListingSearch implements ListingSearch {

  private final JdbcClient jdbc;

  JdbcListingSearch(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public ResultPage find(SearchCriteria criteria, int size) {
    Filter filter = filter(criteria);
    Cursor cursor = criteria.cursor();
    Direction direction = cursor == null ? Direction.AFTER : cursor.direction();
    boolean backwards = direction == Direction.BEFORE;
    List<StoredListing> rows = rows(filter, cursor, direction, size);
    boolean moreInReadingOrder = rows.size() > size;
    List<StoredListing> page = new ArrayList<>(rows.subList(0, Math.min(size, rows.size())));
    if (backwards) {
      Collections.reverse(page);
    }
    // An empty page has no edge to link from, so it has no link on that side either.
    boolean moreOnTheOtherSide =
        cursor != null && !page.isEmpty() && existsOnTheOtherSide(filter, page, direction);
    Map<UUID, List<String>> keywords = keywordsOf(page);
    List<Listing> listings =
        page.stream()
            .map(row -> row.withKeywords(keywords.getOrDefault(row.id(), List.of())))
            .toList();
    return backwards
        ? new ResultPage(listings, moreOnTheOtherSide, moreInReadingOrder)
        : new ResultPage(listings, moreInReadingOrder, moreOnTheOtherSide);
  }

  @Override
  public List<String> keywords() {
    return jdbc.sql(
            """
            SELECT DISTINCT k.keyword
            FROM listing_keywords k JOIN listings l ON l.id = k.listing_id
            WHERE l.deleted_at IS NULL
            ORDER BY k.keyword
            """)
        .query(String.class)
        .list();
  }

  @Override
  public boolean isKeywordOfALiveListing(String keyword) {
    return jdbc.sql(
            """
            SELECT EXISTS (
              SELECT 1
              FROM listing_keywords k JOIN listings l ON l.id = k.listing_id
              WHERE l.deleted_at IS NULL AND k.keyword = :keyword)
            """)
        .param("keyword", keyword)
        .query(Boolean.class)
        .single();
  }

  /** One row more than the page, so that the extra row tells whether a page follows. */
  private List<StoredListing> rows(Filter filter, Cursor cursor, Direction direction, int size) {
    boolean backwards = direction == Direction.BEFORE;
    Map<String, Object> parameters = new HashMap<>(filter.parameters());
    parameters.put("limit", size + 1);
    String clause = filter.clause();
    if (cursor != null) {
      clause += " AND " + keyset(backwards ? ">" : "<", "cursor");
      parameters.put("cursor", cursor.listingId());
    }
    String order = backwards ? "l.published_at ASC, l.id ASC" : "l.published_at DESC, l.id DESC";
    return jdbc.sql(
            """
            SELECT l.id, l.donor_id, l.title, l.description, l.item_condition, l.zone,
                   l.delivery, l.published_at, l.updated_at, l.given, l.deleted_at, l.version
            FROM listings l
            WHERE \
            """
                + clause
                + " ORDER BY "
                + order
                + " LIMIT :limit")
        .params(parameters)
        .query(JdbcListingSearch::storedListing)
        .list();
  }

  private boolean existsOnTheOtherSide(
      Filter filter, List<StoredListing> page, Direction direction) {
    boolean backwards = direction == Direction.BEFORE;
    Map<String, Object> parameters = new HashMap<>(filter.parameters());
    parameters.put("edge", backwards ? page.getLast().id() : page.getFirst().id());
    return jdbc.sql(
            "SELECT EXISTS (SELECT 1 FROM listings l WHERE "
                + filter.clause()
                + " AND "
                + keyset(backwards ? "<" : ">", "edge")
                + ")")
        .params(parameters)
        .query(Boolean.class)
        .single();
  }

  /**
   * The keyset predicate written out in full (no row-value comparison), so that H2 and PostgreSQL
   * read it the same way. The instant is read from the edge listing, which may be deleted: a cursor
   * stays valid.
   */
  private static String keyset(String comparison, String parameter) {
    String publishedAt = "(SELECT c.published_at FROM listings c WHERE c.id = :" + parameter + ")";
    return "(l.published_at "
        + comparison
        + " "
        + publishedAt
        + " OR (l.published_at = "
        + publishedAt
        + " AND l.id "
        + comparison
        + " :"
        + parameter
        + "))";
  }

  private static Filter filter(SearchCriteria criteria) {
    List<String> predicates = new ArrayList<>(List.of("l.deleted_at IS NULL"));
    Map<String, Object> parameters = new HashMap<>();
    if (criteria.text() != null) {
      predicates.add(
          "(lower(l.title) LIKE lower(:text) ESCAPE '\\'"
              + " OR lower(l.description) LIKE lower(:text) ESCAPE '\\')");
      parameters.put("text", "%" + likeLiteral(criteria.text()) + "%");
    }
    if (criteria.zone() != null) {
      predicates.add("l.zone = :zone");
      parameters.put("zone", criteria.zone().code());
    }
    if (criteria.condition() != null) {
      predicates.add("l.item_condition = :condition");
      parameters.put("condition", criteria.condition().code());
    }
    if (criteria.delivery() != null) {
      predicates.add("l.delivery = :delivery");
      parameters.put("delivery", criteria.delivery().code());
    }
    // The name of a parameter holds the index only, never a value of the request.
    for (int index = 0; index < criteria.keywords().size(); index++) {
      predicates.add(
          "EXISTS (SELECT 1 FROM listing_keywords k WHERE k.listing_id = l.id"
              + " AND k.keyword = :keyword"
              + index
              + ")");
      parameters.put("keyword" + index, criteria.keywords().get(index));
    }
    return new Filter(String.join(" AND ", predicates), parameters);
  }

  /** The backslash first, so that the escapes added for `%` and `_` stay single. */
  private static String likeLiteral(String text) {
    return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }

  private Map<UUID, List<String>> keywordsOf(List<StoredListing> rows) {
    // An empty IN list is invalid SQL.
    if (rows.isEmpty()) {
      return Map.of();
    }
    return jdbc
        .sql(
            """
            SELECT listing_id, keyword
            FROM listing_keywords
            WHERE listing_id IN (:ids)
            ORDER BY listing_id, position
            """)
        .param("ids", rows.stream().map(StoredListing::id).toList())
        .query((result, rowNumber) ->
            Map.entry(result.getObject("listing_id", UUID.class), result.getString("keyword")))
        .list()
        .stream()
        .collect(
            Collectors.groupingBy(
                Map.Entry::getKey, Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
  }

  private static StoredListing storedListing(ResultSet result, int rowNumber) throws SQLException {
    return new StoredListing(
        result.getObject("id", UUID.class),
        result.getObject("donor_id", UUID.class),
        result.getString("title"),
        result.getString("description"),
        Condition.fromCode(result.getString("item_condition")),
        Zone.fromCode(result.getString("zone")),
        Delivery.fromCode(result.getString("delivery")),
        instant(result, "published_at"),
        instant(result, "updated_at"),
        result.getBoolean("given"),
        instant(result, "deleted_at"),
        result.getLong("version"));
  }

  private static Instant instant(ResultSet result, String column) throws SQLException {
    OffsetDateTime value = result.getObject(column, OffsetDateTime.class);
    return value == null ? null : value.toInstant();
  }

  private record Filter(String clause, Map<String, Object> parameters) {}

  private record StoredListing(
      UUID id,
      UUID donorId,
      String title,
      String description,
      Condition condition,
      Zone zone,
      Delivery delivery,
      Instant publishedAt,
      Instant updatedAt,
      boolean given,
      Instant deletedAt,
      long version) {

    Listing withKeywords(List<String> keywords) {
      return new Listing(
          id,
          donorId,
          title,
          description,
          condition,
          zone,
          delivery,
          new Keywords(keywords),
          publishedAt,
          updatedAt,
          given,
          deletedAt,
          version);
    }
  }
}
