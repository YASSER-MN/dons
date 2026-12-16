package fr.uca.dons.support;

import java.util.regex.Pattern;

/** The forms of an entity tag (RFC 9110, section 8.8.3). */
public final class EntityTags {

  /** A strong tag: an opaque quoted string with no {@code W/} prefix. */
  public static final Pattern STRONG = Pattern.compile("\"[^\"]+\"");

  private EntityTags() {}
}
