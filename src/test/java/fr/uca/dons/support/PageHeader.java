package fr.uca.dons.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

/** The header of an HTML page: its markup and its links, in order. */
public record PageHeader(String html, List<Link> links) {

  /** The value of {@code aria-current} is empty on a link without it. */
  public record Link(String url, String current, String text) {

    public static Link to(String url, String text) {
      return new Link(url, "", text);
    }
  }

  private static final Pattern HEADER = Pattern.compile("<header>(.*?)</header>", Pattern.DOTALL);
  private static final Pattern LINK =
      Pattern.compile("<a href=\"([^\"]*)\"(?: aria-current=\"([^\"]*)\")?>([^<]*)</a>");

  public static PageHeader of(String body) {
    List<String> headers = HEADER.matcher(body).results().map(result -> result.group(1)).toList();
    assertThat(headers).as("headers of the page").hasSize(1);
    String html = headers.get(0);
    return new PageHeader(html, LINK.matcher(html).results().map(PageHeader::link).toList());
  }

  private static Link link(MatchResult anchor) {
    String current = anchor.group(2) == null ? "" : anchor.group(2);
    return new Link(anchor.group(1), current, anchor.group(3));
  }

  /** All the links, the current one included, each without its mark. */
  public List<Link> linksWithoutTheirMark() {
    return links.stream().map(link -> Link.to(link.url(), link.text())).toList();
  }

  public List<Link> markedLinks() {
    return links.stream().filter(link -> !link.current().isEmpty()).toList();
  }
}
