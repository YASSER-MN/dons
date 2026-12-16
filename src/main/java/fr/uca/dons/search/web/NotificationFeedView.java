package fr.uca.dons.search.web;

import java.util.List;

/**
 * The id names the collection without its cursor, so every page belongs to one feed (RFC 5005,
 * section 3). Dates are RFC 3339 texts (RFC 4287, section 3.3).
 */
record NotificationFeedView(
    String type,
    String pageType,
    String apiType,
    String id,
    String self,
    String updated,
    List<String> next,
    List<String> previous,
    List<Entry> entries) {

  /** A notification has no content, so its listing page is the alternate (RFC 4287, 4.1.1). */
  record Entry(String id, String title, String updated, String published, String listing) {}
}
