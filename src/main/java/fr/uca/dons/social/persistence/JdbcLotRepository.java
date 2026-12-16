package fr.uca.dons.social.persistence;

import fr.uca.dons.shared.InstantKeyset;
import fr.uca.dons.shared.KeysetPage;
import fr.uca.dons.shared.PageDirection;
import fr.uca.dons.social.application.LotCursor;
import fr.uca.dons.social.application.LotPage;
import fr.uca.dons.social.application.LotRepository;
import fr.uca.dons.social.domain.Lot;
import fr.uca.dons.social.domain.LotItem;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcLotRepository implements LotRepository {

  private static final String OF_THE_USER = "(creator_id = :userId or donor_id = :userId)";

  /** The join that keeps an empty lot and leaves out the deleted listings. */
  private static final String LIVE_ITEMS =
      """
       left join (
        select lot_items.lot_id, lot_items.listing_id, lot_items.added_at,
          listings.title, listings.given
        from lot_items join listings on listings.id = lot_items.listing_id
        where listings.deleted_at is null) items
      """;

  private final JdbcClient jdbc;

  JdbcLotRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public Optional<Lot> find(UUID lotId) {
    return lots(
            jdbc.sql(
                    "select lots.*, items.listing_id, items.title, items.given from lots"
                        + LIVE_ITEMS
                        + "on items.lot_id = lots.id where lots.id = :lotId"
                        + " order by items.added_at, items.listing_id")
                .param("lotId", lotId)
                .query((result, row) -> ItemOfLot.of(result))
                .list())
        .stream()
        .findFirst();
  }

  @Override
  public LotPage list(UUID userId, LotCursor cursor, int size) {
    PageDirection direction = cursor == null ? PageDirection.AFTER : cursor.direction();
    boolean backwards = direction == PageDirection.BEFORE;
    KeysetPage<Lot> page =
        KeysetPage.of(
            lots(rows(userId, cursor, backwards, size)),
            size,
            cursor != null,
            direction,
            edge -> lotOnTheOtherSide(userId, edge, backwards));
    return new LotPage(page.items(), page.hasNext(), page.hasPrevious());
  }

  /**
   * One lot more than the page, so that the extra lot tells whether a page follows. The items join
   * outside the limit, so the limit counts lots, and each lot gives one row for each item.
   */
  private List<ItemOfLot> rows(UUID userId, LotCursor cursor, boolean backwards, int size) {
    String edge =
        cursor == null
            ? ""
            : " and " + InstantKeyset.predicate("created_at", backwards ? ">" : "<");
    JdbcClient.StatementSpec statement =
        jdbc.sql(pageQuery(edge, backwards ? " asc" : " desc"))
            .param("userId", userId)
            .param("limit", size + 1);
    if (cursor != null) {
      statement =
          statement
              .param("instant", cursor.createdAt().atOffset(ZoneOffset.UTC))
              .param("id", cursor.id());
    }
    return statement.query((result, row) -> ItemOfLot.of(result)).list();
  }

  private static String pageQuery(String edge, String direction) {
    return "select page.*, items.listing_id, items.title, items.given from (select * from lots"
        + " where "
        + OF_THE_USER
        + edge
        + " order by created_at"
        + direction
        + ", id"
        + direction
        + " limit :limit) page"
        + LIVE_ITEMS
        + "on items.lot_id = page.id order by page.created_at"
        + direction
        + ", page.id"
        + direction
        + ", items.added_at, items.listing_id";
  }

  private boolean lotOnTheOtherSide(UUID userId, List<Lot> page, boolean backwards) {
    Lot edge = backwards ? page.getLast() : page.getFirst();
    return jdbc.sql(
            "select exists (select 1 from lots where "
                + OF_THE_USER
                + " and "
                + InstantKeyset.predicate("created_at", backwards ? "<" : ">")
                + ")")
        .param("userId", userId)
        .param("instant", edge.createdAt().atOffset(ZoneOffset.UTC))
        .param("id", edge.id())
        .query(Boolean.class)
        .single();
  }

  @Override
  public List<UUID> findOffersOf(UUID listingId, int limit) {
    return jdbc.sql(
            """
            select lots.id from lots join lot_items on lot_items.lot_id = lots.id
            where lot_items.listing_id = :listingId and lots.creator_id = lots.donor_id
            order by lots.created_at desc, lots.id desc
            limit :limit
            """)
        .param("listingId", listingId)
        .param("limit", limit)
        .query((result, row) -> result.getObject("id", UUID.class))
        .list();
  }

  @Override
  public void add(Lot lot) {
    OffsetDateTime createdAt = lot.createdAt().atOffset(ZoneOffset.UTC);
    jdbc.sql(
            """
            insert into lots (id, creator_id, donor_id, created_at, version)
            values (:id, :creatorId, :donorId, :createdAt, :version)
            """)
        .param("id", lot.id())
        .param("creatorId", lot.creatorId())
        .param("donorId", lot.donorId())
        .param("createdAt", createdAt)
        .param("version", lot.version())
        .update();
    lot.items().forEach(item -> insertItem(lot.id(), item.listingId(), createdAt));
  }

  @Override
  public Optional<Lot> lock(UUID lotId) {
    return jdbc.sql("select id from lots where id = :lotId for update")
        .param("lotId", lotId)
        .query((result, row) -> result.getObject("id", UUID.class))
        .optional()
        .flatMap(this::find);
  }

  @Override
  public void addItem(UUID lotId, UUID listingId, Instant addedAt) {
    insertItem(lotId, listingId, addedAt.atOffset(ZoneOffset.UTC));
    raiseVersion(lotId);
  }

  @Override
  public void removeItem(UUID lotId, UUID listingId) {
    jdbc.sql("delete from lot_items where lot_id = :lotId and listing_id = :listingId")
        .param("lotId", lotId)
        .param("listingId", listingId)
        .update();
    raiseVersion(lotId);
  }

  private void insertItem(UUID lotId, UUID listingId, OffsetDateTime addedAt) {
    jdbc.sql(
            """
            insert into lot_items (lot_id, listing_id, added_at)
            values (:lotId, :listingId, :addedAt)
            """)
        .param("lotId", lotId)
        .param("listingId", listingId)
        .param("addedAt", addedAt)
        .update();
  }

  /** No check of the old version: the writer holds the lock of the row. */
  private void raiseVersion(UUID lotId) {
    jdbc.sql("update lots set version = version + 1 where id = :lotId")
        .param("lotId", lotId)
        .update();
  }

  @Override
  public void delete(Lot lot) {
    int deleted =
        jdbc.sql("delete from lots where id = :id and version = :version")
            .param("id", lot.id())
            .param("version", lot.version())
            .update();
    if (deleted == 0) {
      throw new OptimisticLockingFailureException("The lot changed after it was read.");
    }
  }

  private static List<Lot> lots(List<ItemOfLot> rows) {
    Map<UUID, List<ItemOfLot>> byLot = new LinkedHashMap<>();
    rows.forEach(row -> byLot.computeIfAbsent(row.lot().id(), id -> new ArrayList<>()).add(row));
    return byLot.values().stream().map(JdbcLotRepository::lot).toList();
  }

  private static Lot lot(List<ItemOfLot> group) {
    Lot lot = group.getFirst().lot();
    return new Lot(
        lot.id(),
        lot.creatorId(),
        lot.donorId(),
        lot.createdAt(),
        lot.version(),
        group.stream().map(ItemOfLot::item).filter(Objects::nonNull).toList());
  }

  /** One row of the join: the columns of a lot and one of its items, or null for an empty lot. */
  private record ItemOfLot(Lot lot, LotItem item) {

    static ItemOfLot of(ResultSet result) throws SQLException {
      UUID listingId = result.getObject("listing_id", UUID.class);
      return new ItemOfLot(
          new Lot(
              result.getObject("id", UUID.class),
              result.getObject("creator_id", UUID.class),
              result.getObject("donor_id", UUID.class),
              result.getObject("created_at", OffsetDateTime.class).toInstant(),
              result.getLong("version"),
              List.of()),
          listingId == null
              ? null
              : new LotItem(listingId, result.getString("title"), result.getBoolean("given")));
    }
  }
}
