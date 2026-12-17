package fr.uca.dons.messaging.persistence;

import fr.uca.dons.messaging.application.ListedMessage;
import fr.uca.dons.messaging.application.MessageCursor;
import fr.uca.dons.messaging.application.MessagePage;
import fr.uca.dons.messaging.application.MessageRepository;
import fr.uca.dons.messaging.domain.Message;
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
class JdbcMessageRepository implements MessageRepository {

  private final JdbcClient jdbc;

  JdbcMessageRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public void add(Message message) {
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
    jdbc.sql(
            """
            update conversations set last_message_at = :createdAt
            where id = :conversationId and last_message_at < :createdAt
            """)
        .param("conversationId", message.conversationId())
        .param("createdAt", message.createdAt().atOffset(ZoneOffset.UTC))
        .update();
  }

  @Override
  public void lockConversation(UUID conversationId) {
    jdbc.sql("select id from conversations where id = :id for update")
        .param("id", conversationId)
        .query(UUID.class)
        .single();
  }

  @Override
  public Optional<ListedMessage> find(UUID conversationId, UUID messageId) {
    return jdbc.sql(
            withAuthors("messages")
                + "where messages.id = :id and messages.conversation_id = :conversationId")
        .param("id", messageId)
        .param("conversationId", conversationId)
        .query((result, row) -> listed(result))
        .optional();
  }

  @Override
  public boolean exists(UUID messageId) {
    return jdbc.sql("select exists (select 1 from messages where id = :id)")
        .param("id", messageId)
        .query(Boolean.class)
        .single();
  }

  @Override
  public MessagePage list(UUID conversationId, MessageCursor cursor, int size) {
    PageDirection direction = cursor == null ? PageDirection.AFTER : cursor.direction();
    boolean backwards = direction == PageDirection.BEFORE;
    KeysetPage<ListedMessage> page =
        KeysetPage.of(
            rows(conversationId, cursor, backwards, size),
            size,
            cursor != null,
            direction,
            edge -> messageOnTheOtherSide(conversationId, edge, backwards));
    return new MessagePage(page.items(), page.hasNext(), page.hasPrevious());
  }

  /** One message more than the page, so that the extra one tells whether a page follows. */
  private List<ListedMessage> rows(
      UUID conversationId, MessageCursor cursor, boolean backwards, int size) {
    String edge =
        cursor == null
            ? ""
            : " and " + InstantKeyset.predicate("created_at", backwards ? ">" : "<");
    JdbcClient.StatementSpec statement =
        jdbc.sql(pageQuery(edge, backwards ? " asc" : " desc"))
            .param("conversationId", conversationId)
            .param("limit", size + 1);
    if (cursor != null) {
      statement =
          statement
              .param("instant", cursor.createdAt().atOffset(ZoneOffset.UTC))
              .param("id", cursor.id());
    }
    return statement.query((result, row) -> listed(result)).list();
  }

  /**
   * The names join outside the subselect: beside the joined table, the bare column id of the keyset
   * would be ambiguous.
   */
  private static String pageQuery(String edge, String direction) {
    return withAuthors(
            "(select * from messages where conversation_id = :conversationId"
                + edge
                + " order by created_at"
                + direction
                + ", id"
                + direction
                + " limit :limit) messages")
        + "order by messages.created_at"
        + direction
        + ", messages.id"
        + direction;
  }

  private boolean messageOnTheOtherSide(
      UUID conversationId, List<ListedMessage> page, boolean backwards) {
    Message edge = (backwards ? page.getLast() : page.getFirst()).message();
    return jdbc.sql(
            "select exists (select 1 from messages where conversation_id = :conversationId and "
                + InstantKeyset.predicate("created_at", backwards ? "<" : ">")
                + ")")
        .param("conversationId", conversationId)
        .param("instant", edge.createdAt().atOffset(ZoneOffset.UTC))
        .param("id", edge.id())
        .query(Boolean.class)
        .single();
  }

  /** The source is the table, or a subselect of it with the alias "messages". */
  private static String withAuthors(String source) {
    return "select messages.*, authors.display_name author_name from "
        + source
        + " join users authors on authors.id = messages.author_id ";
  }

  private static ListedMessage listed(ResultSet result) throws SQLException {
    return new ListedMessage(
        new Message(
            result.getObject("id", UUID.class),
            result.getObject("conversation_id", UUID.class),
            result.getObject("author_id", UUID.class),
            result.getString("text"),
            result.getObject("created_at", OffsetDateTime.class).toInstant()),
        result.getString("author_name"));
  }
}
