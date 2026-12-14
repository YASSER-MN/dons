package fr.uca.dons.search.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import fr.uca.dons.search.application.SearchCursor;
import fr.uca.dons.shared.PageDirection;
import fr.uca.dons.shared.web.SearchLinks;
import java.util.UUID;
import org.springframework.hateoas.Link;
import org.springframework.stereotype.Component;

@Component
class SearchLinkBuilder implements SearchLinks {

  @Override
  public Link toTheSearches(UUID userId) {
    return Link.of(searchesOf(userId, null), "searches");
  }

  static String searchOf(UUID ownerId, UUID searchId) {
    return linkTo(SearchesController.class, ownerId).slash(searchId).toUri().toString();
  }

  /** An absent cursor adds no query parameter, so the first page is the collection itself. */
  static String searchesOf(UUID ownerId, SearchCursor cursor) {
    String after = null;
    String before = null;
    if (cursor != null && cursor.direction() == PageDirection.AFTER) {
      after = SearchCursorToken.write(cursor);
    } else if (cursor != null) {
      before = SearchCursorToken.write(cursor);
    }
    return linkTo(
            methodOn(SearchesController.class).page(ownerId, after, before, null, null, null, null))
        .toUri()
        .toString();
  }
}
