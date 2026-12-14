package fr.uca.dons.search.persistence;

import fr.uca.dons.search.application.SavedSearchRepository;
import fr.uca.dons.search.application.SearchCursor;
import fr.uca.dons.search.application.SearchPage;
import fr.uca.dons.search.domain.SavedSearch;
import fr.uca.dons.shared.KeysetPage;
import fr.uca.dons.shared.PageDirection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcSavedSearchRepository implements SavedSearchRepository {

  private final JdbcAggregateOperations aggregates;
  private final JdbcClient jdbc;

  JdbcSavedSearchRepository(JdbcAggregateOperations aggregates, JdbcClient jdbc) {
    this.aggregates = aggregates;
    this.jdbc = jdbc;
  }

  @Override
  public SavedSearch save(SavedSearch search) {
    return aggregates.save(SavedSearchRow.of(search)).toSavedSearch();
  }

  @Override
  public Optional<SavedSearch> find(UUID searchId) {
    return Optional.ofNullable(aggregates.findById(searchId, SavedSearchRow.class))
        .map(SavedSearchRow::toSavedSearch);
  }

  @Override
  public void delete(SavedSearch search) {
    aggregates.delete(SavedSearchRow.of(search));
  }

  @Override
  public SearchPage list(UUID ownerId, SearchCursor cursor, int size) {
    PageDirection direction = cursor == null ? PageDirection.AFTER : cursor.direction();
    boolean backwards = direction == PageDirection.BEFORE;
    KeysetPage<SavedSearch> page =
        KeysetPage.of(
            searches(ownerId, rows(ownerId, cursor, backwards, size)),
            size,
            cursor != null,
            direction,
            edge -> searchOnTheOtherSide(ownerId, edge, backwards));
    return new SearchPage(page.items(), page.hasNext(), page.hasPrevious());
  }

  /**
   * One search more than the page, so that the extra search tells whether a page follows. The id
   * breaks a tie of two instants, in the direction of the instant. The keywords join outside the
   * limit, so the limit counts searches, and each search gives one row for each keyword.
   */
  private List<KeywordOfSearch> rows(
      UUID ownerId, SearchCursor cursor, boolean backwards, int size) {
    String edge = cursor == null ? "" : " and " + keyset(backwards ? ">" : "<");
    JdbcClient.StatementSpec statement =
        jdbc.sql(pageQuery(edge, backwards ? " asc" : " desc"))
            .param("ownerId", ownerId)
            .param("limit", size + 1);
    if (cursor != null) {
      statement =
          statement
              .param("createdAt", cursor.createdAt().atOffset(ZoneOffset.UTC))
              .param("id", cursor.id());
    }
    return statement.query((result, row) -> KeywordOfSearch.of(result)).list();
  }

  private static String pageQuery(String edge, String direction) {
    return """
    select page.*, k.keyword from (
      select id, text, zone, item_condition, delivery, notify, created_at, version
      from saved_searches where owner_id = :ownerId\
    """
        + edge
        + " order by created_at"
        + direction
        + ", id"
        + direction
        + """
         limit :limit) page
        left join saved_search_keywords k on k.search_id = page.id
        order by page.created_at\
        """
        + direction
        + ", page.id"
        + direction
        + ", k.position";
  }

  private static List<SavedSearch> searches(UUID ownerId, List<KeywordOfSearch> rows) {
    Map<UUID, List<KeywordOfSearch>> bySearch = new LinkedHashMap<>();
    rows.forEach(row -> bySearch.computeIfAbsent(row.id(), id -> new ArrayList<>()).add(row));
    return bySearch.values().stream().map(group -> savedSearch(ownerId, group)).toList();
  }

  private static SavedSearch savedSearch(UUID ownerId, List<KeywordOfSearch> group) {
    KeywordOfSearch first = group.getFirst();
    List<SearchKeywordRow> keywords =
        group.stream()
            .filter(row -> row.keyword() != null)
            .map(row -> new SearchKeywordRow(row.keyword()))
            .toList();
    return new SavedSearchRow(
            first.id(),
            ownerId,
            first.text(),
            first.zone(),
            first.condition(),
            first.delivery(),
            keywords,
            first.notifies(),
            first.createdAt().toInstant(),
            first.version())
        .toSavedSearch();
  }

  private boolean searchOnTheOtherSide(UUID ownerId, List<SavedSearch> page, boolean backwards) {
    SavedSearch edge = backwards ? page.getLast() : page.getFirst();
    return jdbc.sql(
            "select exists (select 1 from saved_searches where owner_id = :ownerId and "
                + keyset(backwards ? "<" : ">")
                + ")")
        .param("ownerId", ownerId)
        .param("createdAt", edge.createdAt().atOffset(ZoneOffset.UTC))
        .param("id", edge.id())
        .query(Boolean.class)
        .single();
  }

  /** It compares with the values of the cursor, so a deleted edge search is still a position. */
  private static String keyset(String comparison) {
    return "(created_at "
        + comparison
        + " :createdAt or (created_at = :createdAt and id "
        + comparison
        + " :id))";
  }

  /** One row of the page: the columns of a search and one of its keywords, or none. */
  private record KeywordOfSearch(
      UUID id,
      String text,
      String zone,
      String condition,
      String delivery,
      boolean notifies,
      OffsetDateTime createdAt,
      long version,
      String keyword) {

    static KeywordOfSearch of(ResultSet result) throws SQLException {
      return new KeywordOfSearch(
          result.getObject("id", UUID.class),
          result.getString("text"),
          result.getString("zone"),
          result.getString("item_condition"),
          result.getString("delivery"),
          result.getBoolean("notify"),
          result.getObject("created_at", OffsetDateTime.class),
          result.getLong("version"),
          result.getString("keyword"));
    }
  }
}
