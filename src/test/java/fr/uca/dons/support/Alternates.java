package fr.uca.dons.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

/** The links to the other representations of a resource (RFC 8288, relation "alternate"). */
public final class Alternates {

  private Alternates() {}

  /**
   * Asserts that the {@code Link} values name the URL once for each of these types, and no more.
   */
  public static void assertTheAlternates(String url, List<String> links, List<String> types) {
    assertThat(links).hasSize(types.size());
    for (String type : types) {
      assertThat(links)
          .anySatisfy(link ->
              assertThat(link)
                  .contains("<" + url + ">", "rel=\"alternate\"", "type=\"" + type + "\""));
    }
  }
}
