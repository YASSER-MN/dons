package fr.uca.dons.messaging.persistence;

import fr.uca.dons.messaging.application.ConversationCursor;
import fr.uca.dons.messaging.application.ConversationPage;
import fr.uca.dons.messaging.application.ConversationRepository;
import fr.uca.dons.messaging.application.ListedConversation;
import fr.uca.dons.messaging.domain.Conversation;
import fr.uca.dons.messaging.domain.Message;
import fr.uca.dons.messaging.domain.Subject;
import fr.uca.dons.shared.InstantKeyset;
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
class JdbcConversationRepository implements ConversationRepository {

  private static final String OF_THE_USER = "(donor_id = :userId or taker_id = :userId)";

  private final JdbcClient jdbc;

  JdbcConversationRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public Optional<ListedConversation> find(UUID conversationId) {
    return jdbc.sql(withNames("conversations") + "where conversations.id = :id")
        .param("id", conversationId)
        .query((result, row) -> listed(result))
        .optional();
  }

  @Override
  public ConversationPage list(UUID userId, ConversationCursor cursor, int size) {
    PageDirection direction = cursor == null ? PageDirection.AFTER : cursor.direction();
    boolean backwards = direction == PageDirection.BEFORE;
    KeysetPage<ListedConversation> page =
        KeysetPage.of(
            rows(userId, cursor, backwards, size),
            size,
            cursor != null,
            direction,
            edge -> conversationOnTheOtherSide(userId, edge, backwards));
    return new ConversationPage(page.items(), page.hasNext(), page.hasPrevious());
  }

  /** One conversation more than the page, so that the extra one tells whether a page follows. */
  private List<ListedConversation> rows(
      UUID userId, ConversationCursor cursor, boolean backwards, int size) {
    String edge =
        cursor == null
            ? ""
            : " and " + InstantKeyset.predicate("last_message_at", backwards ? ">" : "<");
    JdbcClient.StatementSpec statement =
        jdbc.sql(pageQuery(edge, backwards ? " asc" : " desc"))
            .param("userId", userId)
            .param("limit", size + 1);
    if (cursor != null) {
      statement =
          statement
              .param("instant", cursor.lastMessageAt().atOffset(ZoneOffset.UTC))
              .param("id", cursor.id());
    }
    return statement.query((result, row) -> listed(result)).list();
  }

  /**
   * The names join outside the subselect: beside the joined tables, the bare column id of the
   * keyset would be ambiguous.
   */
  private static String pageQuery(String edge, String direction) {
    return withNames(
            "(select * from conversations where "
                + OF_THE_USER
                + edge
                + " order by last_message_at"
                + direction
                + ", id"
                + direction
                + " limit :limit) conversations")
        + "order by conversations.last_message_at"
        + direction
        + ", conversations.id"
        + direction;
  }

  private boolean conversationOnTheOtherSide(
      UUID userId, List<ListedConversation> page, boolean backwards) {
    Conversation edge = (backwards ? page.getLast() : page.getFirst()).conversation();
    return jdbc.sql(
            "select exists (select 1 from conversations where "
                + OF_THE_USER
                + " and "
                + InstantKeyset.predicate("last_message_at", backwards ? "<" : ">")
                + ")")
        .param("userId", userId)
        .param("instant", edge.lastMessageAt().atOffset(ZoneOffset.UTC))
        .param("id", edge.id())
        .query(Boolean.class)
        .single();
  }

  @Override
  public Optional<UUID> findIdOf(Subject subject, UUID takerId) {
    return jdbc.sql(
            """
            select id from conversations
            where taker_id = :takerId and (listing_id = :listingId or lot_id = :lotId)
            """)
        .param("takerId", takerId)
        .param("listingId", listingOf(subject))
        .param("lotId", lotOf(subject))
        .query(UUID.class)
        .optional();
  }

  @Override
  public void add(Conversation conversation, Message firstMessage) {
    jdbc.sql(
            """
            insert into conversations
              (id, listing_id, lot_id, donor_id, taker_id, created_at, last_message_at, version)
            values
              (:id, :listingId, :lotId, :donorId, :takerId, :createdAt, :lastMessageAt, :version)
            """)
        .param("id", conversation.id())
        .param("listingId", listingOf(conversation.subject()))
        .param("lotId", lotOf(conversation.subject()))
        .param("donorId", conversation.donorId())
        .param("takerId", conversation.takerId())
        .param("createdAt", conversation.createdAt().atOffset(ZoneOffset.UTC))
        .param("lastMessageAt", conversation.lastMessageAt().atOffset(ZoneOffset.UTC))
        .param("version", conversation.version())
        .update();
    insertMessage(firstMessage);
  }

  private void insertMessage(Message message) {
    jdbc.sql(
            """
            insert into messages (id, conversation_id, author_id, text, created_at)
            values (:id, :conversationId, :authorId, :text, :createdAt)
            """)
        .param("id", message.id())
        .param("conversationId", message.conversationId())
        .param("authorId", message.authorId())
        .param("text", message.text())
        .param("createdAt", message.createdAt().atOffset(ZoneOffset.UTC))
        .update();
  }

  /** The source is the table, or a subselect of it with the alias "conversations". */
  private static String withNames(String source) {
    return "select conversations.*, donors.display_name donor_name,"
        + " takers.display_name taker_name, listings.title listing_title from "
        + source
        + """
         join users donors on donors.id = conversations.donor_id
         join users takers on takers.id = conversations.taker_id
         left join listings on listings.id = conversations.listing_id and listings.deleted_at is null
        """;
  }

  private static UUID listingOf(Subject subject) {
    return subject instanceof Subject.OfListing(UUID listingId) ? listingId : null;
  }

  private static UUID lotOf(Subject subject) {
    return subject instanceof Subject.OfLot(UUID lotId) ? lotId : null;
  }

  private static ListedConversation listed(ResultSet result) throws SQLException {
    return new ListedConversation(
        new Conversation(
            result.getObject("id", UUID.class),
            subject(result),
            result.getObject("donor_id", UUID.class),
            result.getObject("taker_id", UUID.class),
            result.getObject("created_at", OffsetDateTime.class).toInstant(),
            result.getObject("last_message_at", OffsetDateTime.class).toInstant(),
            result.getLong("version")),
        result.getString("donor_name"),
        result.getString("taker_name"),
        result.getString("listing_title"));
  }

  private static Subject subject(ResultSet result) throws SQLException {
    UUID listingId = result.getObject("listing_id", UUID.class);
    if (listingId != null) {
      return new Subject.OfListing(listingId);
    }
    UUID lotId = result.getObject("lot_id", UUID.class);
    return lotId == null ? null : new Subject.OfLot(lotId);
  }
}
