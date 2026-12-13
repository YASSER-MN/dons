package fr.uca.dons.shared.web;

import java.util.ArrayList;
import java.util.List;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;

/**
 * The links to the pages beside a page of a collection. {@code prev} and {@code next} are lists of
 * one address or none, so that the pager shows a link with a section and no logic.
 */
public record Pagination(List<String> prev, List<String> next, boolean shown) {

  /** The number of items on one page of each paged collection. */
  public static final int PAGE_SIZE = 20;

  public Pagination {
    prev = List.copyOf(prev);
    next = List.copyOf(next);
  }

  public static Pagination of(List<String> prev, List<String> next) {
    return new Pagination(prev, next, !prev.isEmpty() || !next.isEmpty());
  }

  /** The same addresses as HAL links, next first. */
  public List<Link> links() {
    List<Link> links = new ArrayList<>();
    next.forEach(address -> links.add(Link.of(address, IanaLinkRelations.NEXT)));
    prev.forEach(address -> links.add(Link.of(address, IanaLinkRelations.PREV)));
    return links;
  }
}
