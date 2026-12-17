package fr.uca.dons.support;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcOperations;

/**
 * Enough rows for a realistic query plan: PostgreSQL reads a small table whole, with or without an
 * index. The number of a row, from 0, is the end of its id.
 */
public final class GeneratedRows {

  private static final String ID_PREFIX = "7d000000-0000-4000-8000-";
  private static final String KEYWORD_PREFIX = "keyword-";

  /** The id of row 0 of each table: a user, a listing and a conversation share it. */
  public static final UUID FIRST_ID = UUID.fromString(ID_PREFIX + "000000000000");

  /** In the title of one listing and in the description of another. */
  public static final String RARE_TEXT = "Xylophone";

  /** A keyword of 20 listings. */
  public static final String KEYWORD = KEYWORD_PREFIX + "0";

  private static final int ROWS = 20_000;
  private static final int USERS = 200;
  private static final int CONVERSATIONS_WITH_MESSAGES = 200;

  private static final String NUMBERS = " from generate_series(0, " + (ROWS - 1) + ") n";
  private static final String INSTANT =
      "timestamp with time zone '2025-01-01 00:00:00Z' + n * interval '1 minute'";

  private GeneratedRows() {}

  public static void insert(JdbcOperations jdbc) {
    insertUsers(jdbc);
    insertListings(jdbc);
    insertFavorites(jdbc);
    insertSearches(jdbc);
    insertNotifications(jdbc);
    insertLots(jdbc);
    insertConversations(jdbc);
    insertMessages(jdbc);
    jdbc.execute("analyze");
  }

  private static void insertUsers(JdbcOperations jdbc) {
    jdbc.execute(
        "insert into users select "
            + id("n")
            + ", 'generated-' || n, 'Generated ' || n, 'none', now(), 0"
            + " from generate_series(0, "
            + (USERS - 1)
            + ") n");
  }

  private static void insertListings(JdbcOperations jdbc) {
    jdbc.execute(
        "insert into listings select "
            + String.join(
                ", ",
                id("n"),
                user("n"),
                "'Objet ' || n || case n when 4521 then ' " + RARE_TEXT + "' else '' end",
                "repeat('Un objet en bon état, à venir chercher. ', 5)"
                    + " || case n when 8765 then '"
                    + RARE_TEXT
                    + "' else '' end",
                "'good', (array['03', '15', '43', '63'])[1 + n % 4], 'hand'",
                INSTANT,
                INSTANT,
                // One listing in five of each donor is given, and one in twenty is deleted.
                "n / " + USERS + " % 5 = 0",
                "case when n / " + USERS + " % 20 = 1 then now() end",
                "0")
            + NUMBERS);
    jdbc.execute(
        "insert into listing_keywords select "
            + String.join(", ", id("n"), "position", keyword("n + position * 500"))
            + NUMBERS
            + " cross join generate_series(0, 1) position");
  }

  private static void insertFavorites(JdbcOperations jdbc) {
    jdbc.execute(
        "insert into favorites select "
            + String.join(", ", user("n + 1 + n / " + USERS), id("n"), INSTANT)
            + NUMBERS);
  }

  private static void insertSearches(JdbcOperations jdbc) {
    jdbc.execute(
        "insert into saved_searches select "
            + String.join(", ", id("n"), user("n"), "null, '03', null, null, true", INSTANT, "0")
            + NUMBERS);
    jdbc.execute(
        "insert into saved_search_keywords select "
            + String.join(", ", id("n"), "0", keyword("n"))
            + NUMBERS);
  }

  /** Five for each search. The factor spreads the rows of one search over the table, as in use. */
  private static void insertNotifications(JdbcOperations jdbc) {
    jdbc.execute(
        "insert into notifications select "
            + String.join(", ", id("(n * 7919 + position) % " + ROWS), id("n"), INSTANT)
            + NUMBERS
            + " cross join generate_series(1, 5) position");
  }

  /** Half of the lots are offers, where the creator is the donor, and half are requests. */
  private static void insertLots(JdbcOperations jdbc) {
    String donor = "n + n / " + USERS + " % 2 * 7";
    jdbc.execute(
        "insert into lots select "
            + String.join(", ", id("n"), user("n"), user(donor), INSTANT, "0")
            + NUMBERS);
    jdbc.execute(
        "insert into lot_items select "
            + String.join(", ", id("n"), id("(" + donor + ") % " + ROWS), INSTANT)
            + NUMBERS);
  }

  /** Half of the conversations are about a lot that is an offer, and half are about a listing. */
  private static void insertConversations(JdbcOperations jdbc) {
    String half = "case n / " + USERS + " % 2 when ";
    jdbc.execute(
        "insert into conversations select "
            + String.join(
                ", ",
                id("n"),
                half + "1 then " + id("n") + " end",
                half + "0 then " + id("n") + " end",
                user("n"),
                user("n + 1 + n / " + USERS),
                INSTANT,
                INSTANT,
                "0")
            + NUMBERS);
  }

  private static void insertMessages(JdbcOperations jdbc) {
    String conversation = id("n % " + CONVERSATIONS_WITH_MESSAGES);
    jdbc.execute(
        "insert into messages select "
            + String.join(", ", id("n"), conversation, user("n"), "'Bonjour ' || n", INSTANT)
            + NUMBERS);
  }

  private static String user(String number) {
    return id("(" + number + ") % " + USERS);
  }

  private static String keyword(String number) {
    return "'" + KEYWORD_PREFIX + "' || (" + number + ") % 2000";
  }

  private static String id(String number) {
    return "('" + ID_PREFIX + "' || lpad((" + number + ")::text, 12, '0'))::uuid";
  }
}
