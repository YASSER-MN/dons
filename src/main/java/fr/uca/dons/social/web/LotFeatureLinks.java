package fr.uca.dons.social.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import fr.uca.dons.shared.PageDirection;
import fr.uca.dons.shared.web.LotLinks;
import fr.uca.dons.social.application.LotCursor;
import java.util.UUID;
import org.springframework.hateoas.Link;
import org.springframework.stereotype.Component;

@Component
class LotFeatureLinks implements LotLinks {

  @Override
  public Link toTheLots(UUID userId) {
    return Link.of(lotsOf(userId, null), "lots");
  }

  /** An absent cursor adds no query parameter, so the first page is the collection itself. */
  static String lotsOf(UUID userId, LotCursor cursor) {
    String after = null;
    String before = null;
    if (cursor != null && cursor.direction() == PageDirection.AFTER) {
      after = LotCursorToken.write(cursor);
    } else if (cursor != null) {
      before = LotCursorToken.write(cursor);
    }
    return linkTo(
            methodOn(LotsController.class).page(userId, after, before, null, null, null, null))
        .toUri()
        .toString();
  }

  static String lotOf(UUID lotId) {
    return linkTo(LotController.class, lotId).toUri().toString();
  }
}
