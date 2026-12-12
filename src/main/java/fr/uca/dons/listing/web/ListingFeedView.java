package fr.uca.dons.listing.web;

import java.util.List;

/**
 * The id names the search without its cursor, so every page of one search belongs to one feed (RFC
 * 5005, section 3). Dates are RFC 3339 texts (RFC 4287, section 3.3).
 */
record ListingFeedView(
    String type,
    String pageType,
    List<String> apiTypes,
    String id,
    String self,
    String updated,
    List<String> next,
    List<String> previous,
    List<Entry> entries) {

  record Entry(
      String id, String title, String updated, String published, String link, String summary) {}
}
