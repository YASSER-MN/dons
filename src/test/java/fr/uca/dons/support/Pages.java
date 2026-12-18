package fr.uca.dons.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.regex.Pattern;

/** The parts of an HTML page. */
public final class Pages {

  /** The hidden field of an edit form; its first group is the version. */
  public static final Pattern VERSION_FIELD =
      Pattern.compile("<input type=\"hidden\" name=\"version\" value=\"([^\"]*)\">");

  private static final String MAIN_START = "<main>";
  private static final String MAIN_END = "</main>";

  private Pages() {}

  public static String main(String body) {
    assertThat(body).containsOnlyOnce(MAIN_START).containsOnlyOnce(MAIN_END);
    return body.substring(body.indexOf(MAIN_START) + MAIN_START.length(), body.indexOf(MAIN_END));
  }
}
