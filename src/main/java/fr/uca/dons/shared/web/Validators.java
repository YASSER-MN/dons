package fr.uca.dons.shared.web;

import fr.uca.dons.shared.CurrentUser;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.http.ETag;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

/**
 * Builds entity tags of the form "version-hash". The hash covers the build, the media type, the
 * language and the text form of the view model, so each representation has its own tag.
 */
@Component
public final class Validators {

  private final String buildId;

  public Validators(ObjectProvider<BuildProperties> buildProperties) {
    BuildProperties build = buildProperties.getIfAvailable();
    this.buildId = build == null || build.getTime() == null ? "dev" : build.getTime().toString();
  }

  /** Strong entity tag: the body is the same byte for byte while the tag is the same. */
  public String strong(long version, Object viewModel, MediaType representation, Locale locale) {
    return "\"" + tag(version, viewModel, representation, locale) + "\"";
  }

  /** Weak entity tag for an HTML page: a page can hold a token that changes at each render. */
  public String weak(long version, Object viewModel, MediaType representation, Locale locale) {
    return "W/\"" + tag(version, viewModel, representation, locale) + "\"";
  }

  /**
   * Weak entity tag for an HTML page. The header of a page depends on its reader, so a reader who
   * logs in or out never gets a 304 for the page of another reader.
   */
  public String page(long version, Object viewModel, Locale locale, CurrentUser reader) {
    String readerId = reader == null ? "anonymous" : reader.id().toString();
    return weak(version, List.of(readerId, viewModel), MediaType.TEXT_HTML, locale);
  }

  /**
   * Evaluates the preconditions of a write in the order of RFC 9110, section 13.2.2. If-None-Match
   * alone cannot prevent a lost update, so a request with neither If-Match nor a valid
   * If-Unmodified-Since gets 428 (RFC 6585, section 3).
   */
  public static void requireMatch(HttpHeaders requestHeaders, long version, Instant lastModified) {
    List<String> ifMatch = requestHeaders.get(HttpHeaders.IF_MATCH);
    long unmodifiedSince = requestHeaders.getIfUnmodifiedSince();
    if (ifMatch != null) {
      requireIfMatch(ifMatch, version);
    } else if (unmodifiedSince != -1
        // The Last-Modified field holds whole seconds (RFC 9110, section 5.6.7).
        && unmodifiedSince < lastModified.truncatedTo(ChronoUnit.SECONDS).toEpochMilli()) {
      throw new PreconditionFailedException();
    }
    requireIfNoneMatch(requestHeaders, version);
    if (ifMatch == null && unmodifiedSince == -1) {
      throw new PreconditionRequiredException();
    }
  }

  /**
   * Evaluates the preconditions of a write to a resource with no modification date. RFC 9110,
   * section 13.1.4: the recipient then ignores If-Unmodified-Since, so only If-Match can prevent a
   * lost update, and a request without it gets 428 (RFC 6585, section 3).
   */
  public static void requireTagMatch(HttpHeaders requestHeaders, long version) {
    List<String> ifMatch = requestHeaders.get(HttpHeaders.IF_MATCH);
    if (ifMatch != null) {
      requireIfMatch(ifMatch, version);
    }
    requireIfNoneMatch(requestHeaders, version);
    if (ifMatch == null) {
      throw new PreconditionRequiredException();
    }
  }

  /** RFC 9110, section 13.1.1: If-Match uses the strong comparison. */
  private static void requireIfMatch(List<String> ifMatch, long version) {
    if (tags(ifMatch).noneMatch(tag -> tag.isWildcard() || !tag.weak() && carries(tag, version))) {
      throw new PreconditionFailedException();
    }
  }

  private static void requireIfNoneMatch(HttpHeaders requestHeaders, long version) {
    List<String> ifNoneMatch = requestHeaders.get(HttpHeaders.IF_NONE_MATCH);
    if (ifNoneMatch != null
        && tags(ifNoneMatch).anyMatch(tag -> tag.isWildcard() || carries(tag, version))) {
      throw new PreconditionFailedException();
    }
  }

  private static Stream<ETag> tags(List<String> fieldValues) {
    return fieldValues.stream().flatMap(value -> ETag.parse(value).stream());
  }

  private static boolean carries(ETag tag, long version) {
    return tag.tag().startsWith(version + "-");
  }

  private String tag(long version, Object viewModel, MediaType representation, Locale locale) {
    String input =
        String.join(
            "|",
            buildId,
            representation.getType() + '/' + representation.getSubtype(),
            locale.toLanguageTag(),
            viewModel.toString());
    try {
      byte[] digest =
          MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8));
      return version + "-" + HexFormat.of().formatHex(digest, 0, 12);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}
