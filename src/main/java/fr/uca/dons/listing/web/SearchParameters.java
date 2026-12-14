package fr.uca.dons.listing.web;

import fr.uca.dons.listing.application.Cursor;
import fr.uca.dons.listing.application.SearchCriteria;
import fr.uca.dons.listing.domain.Condition;
import fr.uca.dons.listing.domain.Delivery;
import fr.uca.dons.listing.domain.Keywords;
import fr.uca.dons.listing.domain.Zone;
import fr.uca.dons.shared.PageDirection;
import fr.uca.dons.shared.web.PathPatterns;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.ErrorResponseException;

/**
 * Reads the query of a search into its criteria, or refuses it with 400. An empty value counts as
 * absent: an HTML form sends its empty fields.
 */
public final class SearchParameters {

  static final String TEXT = "q";
  static final String ZONE = "zone";
  static final String KEYWORD = "keyword";
  static final String CONDITION = "condition";
  static final String DELIVERY = "delivery";
  private static final String AFTER = "after";
  private static final String BEFORE = "before";

  private static final Pattern LISTING_ID = Pattern.compile(PathPatterns.UUID);

  private SearchParameters() {}

  /** The search form sends its keywords as one text, as the edit form does. */
  public static SearchCriteria ofPage(MultiValueMap<String, String> query) {
    return criteria(query, formKeywords(query), cursor(query));
  }

  /**
   * The filters of a search page, for a page that shows no results: its cursor is ignored, since a
   * saved search holds no page.
   */
  public static SearchCriteria ofFilters(MultiValueMap<String, String> query) {
    return criteria(query, formKeywords(query), null);
  }

  /** The search URI template expands the keywords as one parameter each (RFC 6570, `keyword*`). */
  static SearchCriteria ofApi(MultiValueMap<String, String> query) {
    return criteria(query, values(query, KEYWORD), cursor(query));
  }

  private static List<String> formKeywords(MultiValueMap<String, String> query) {
    return values(query, KEYWORD).stream()
        .flatMap(keywords -> KeywordText.slugsOf(keywords).stream())
        .toList();
  }

  /**
   * The query of a search, in one fixed order, so that one search has one URL and one cache entry.
   * A parameter that the search does not read is left out.
   */
  static MultiValueMap<String, String> query(SearchCriteria criteria, Cursor cursor) {
    MultiValueMap<String, String> query = new LinkedMultiValueMap<>();
    if (criteria.text() != null) {
      query.add(TEXT, criteria.text());
    }
    if (criteria.zone() != null) {
      query.add(ZONE, criteria.zone().code());
    }
    criteria.keywords().forEach(keyword -> query.add(KEYWORD, keyword));
    if (criteria.condition() != null) {
      query.add(CONDITION, criteria.condition().code());
    }
    if (criteria.delivery() != null) {
      query.add(DELIVERY, criteria.delivery().code());
    }
    if (cursor != null) {
      query.add(
          cursor.direction() == PageDirection.AFTER ? AFTER : BEFORE,
          cursor.listingId().toString());
    }
    return query;
  }

  private static SearchCriteria criteria(
      MultiValueMap<String, String> query, List<String> keywords, Cursor cursor) {
    String text = single(query, TEXT);
    if (text != null && text.length() > SearchCriteria.TEXT_MAX_LENGTH) {
      throw invalid();
    }
    String zone = single(query, ZONE);
    String condition = single(query, CONDITION);
    String delivery = single(query, DELIVERY);
    List<String> givenKeywords = keywords.stream().filter(keyword -> !keyword.isEmpty()).toList();
    if (givenKeywords.size() > Keywords.MAX_COUNT) {
      throw invalid();
    }
    // The domain types hold the rules of the codes and of the keywords, so they live in one place.
    try {
      return new SearchCriteria(
          text,
          zone == null ? null : Zone.fromCode(zone),
          condition == null ? null : Condition.fromCode(condition),
          delivery == null ? null : Delivery.fromCode(delivery),
          new Keywords(givenKeywords.stream().distinct().toList()).slugs(),
          cursor);
    } catch (IllegalArgumentException broken) {
      throw invalid();
    }
  }

  private static Cursor cursor(MultiValueMap<String, String> query) {
    String after = single(query, AFTER);
    String before = single(query, BEFORE);
    if (after != null && before != null) {
      throw invalid();
    }
    if (after != null) {
      return new Cursor(listingId(after), PageDirection.AFTER);
    }
    return before == null ? null : new Cursor(listingId(before), PageDirection.BEFORE);
  }

  /** The links write an id in lower case, so another spelling is no link of the server. */
  private static UUID listingId(String value) {
    if (!LISTING_ID.matcher(value).matches()) {
      throw invalid();
    }
    return UUID.fromString(value);
  }

  private static String single(MultiValueMap<String, String> query, String name) {
    List<String> values = values(query, name);
    if (values.size() > 1) {
      throw invalid();
    }
    return values.isEmpty() ? null : values.getFirst();
  }

  static ErrorResponseException invalid() {
    return new ErrorResponseException(HttpStatus.BAD_REQUEST);
  }

  private static List<String> values(MultiValueMap<String, String> query, String name) {
    return query.getOrDefault(name, List.of()).stream()
        .map(String::strip)
        .filter(value -> !value.isEmpty())
        .toList();
  }
}
