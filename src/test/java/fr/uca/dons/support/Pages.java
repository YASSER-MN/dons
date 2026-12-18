package fr.uca.dons.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.regex.Pattern;

/** The parts of an HTML page. */
public final class Pages {

  /** The hidden field of an edit form; its first group is the version. */
  public static final Pattern VERSION_FIELD =
      Pattern.compile("<input type=\"hidden\" name=\"version\" value=\"([^\"]*)\">");

  public static final String ACTIONS_START = "<div class=\"actions\">";

  private static final String MAIN_START = "<main>";
  private static final String MAIN_END = "</main>";
  private static final Pattern ACTIONS =
      Pattern.compile(ACTIONS_START + "\n(.*?)</div>", Pattern.DOTALL);

  private Pages() {}

  public static String main(String body) {
    assertThat(body).containsOnlyOnce(MAIN_START).containsOnlyOnce(MAIN_END);
    return body.substring(body.indexOf(MAIN_START) + MAIN_START.length(), body.indexOf(MAIN_END));
  }

  /** The actions of the page in order, one line of markup for each. */
  public static List<String> actions(String body) {
    List<String> blocks = ACTIONS.matcher(body).results().map(block -> block.group(1)).toList();
    assertThat(blocks).as("action blocks of the page").hasSize(1);
    return blocks.get(0).lines().toList();
  }
}
