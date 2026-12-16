package fr.uca.dons.shared.web;

import java.time.Clock;
import java.time.Instant;
import java.util.regex.Pattern;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

/** The rules that every Atom feed of the application shares. */
@Component
public class AtomFeeds {

  /**
   * A view sets its own content type only when the response has none, so a feed handler sets this
   * one with its charset.
   */
  public static final String CONTENT_TYPE = MediaType.APPLICATION_ATOM_XML_VALUE + ";charset=UTF-8";

  /** The complement of the production Char of XML 1.0, section 2.2. */
  private static final Pattern NOT_XML_CHARACTER =
      Pattern.compile("[^\\t\\n\\r\\x{20}-\\x{D7FF}\\x{E000}-\\x{FFFD}\\x{10000}-\\x{10FFFF}]");

  private final Instant emptyFeedUpdated;

  /**
   * An empty page has no entry to date it. It takes the build time, or the start of a run with no
   * build information: a date that changes at each request would change the tag of the page.
   */
  AtomFeeds(ObjectProvider<BuildProperties> buildProperties, Clock clock) {
    BuildProperties build = buildProperties.getIfAvailable();
    this.emptyFeedUpdated =
        build == null || build.getTime() == null ? clock.instant() : build.getTime();
  }

  public Instant emptyFeedUpdated() {
    return emptyFeedUpdated;
  }

  /**
   * The HTML escaper of the templates leaves control characters as they are, and XML 1.0 (section
   * 2.2) forbids them even as references, so a feed drops them.
   */
  public static String xmlText(String text) {
    return NOT_XML_CHARACTER.matcher(text).replaceAll("");
  }
}
