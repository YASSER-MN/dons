package fr.uca.dons.listing.web;

import java.util.List;
import java.util.regex.Pattern;

/**
 * The keywords as an HTML form sends them: one text, the keywords separated by spaces or commas.
 */
public final class KeywordText {

  /** The name of the keyword text in each form that has one. */
  public static final String FIELD = "keywords";

  /** Ten keywords of 30 characters, each pair separated by a comma and a space. */
  public static final int MAX_LENGTH = 318;

  private static final Pattern SEPARATORS = Pattern.compile("[ ,]+");

  private KeywordText() {}

  /** The slugs of the keyword text of a form, or null when the form sent no such field. */
  public static List<String> slugsOf(String text) {
    return text == null
        ? null
        : SEPARATORS.splitAsStream(text).filter(part -> !part.isEmpty()).toList();
  }
}
