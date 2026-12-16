package fr.uca.dons.social.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import fr.uca.dons.shared.PageDirection;
import fr.uca.dons.shared.web.LotLinks;
import fr.uca.dons.social.application.LotCursor;
import fr.uca.dons.social.application.LotService;
import java.util.List;
import java.util.UUID;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.LinkRelation;
import org.springframework.hateoas.TemplateVariable;
import org.springframework.hateoas.TemplateVariables;
import org.springframework.hateoas.UriTemplate;
import org.springframework.stereotype.Component;

@Component
class LotFeatureLinks implements LotLinks {

  private final LotService lots;

  LotFeatureLinks(LotService lots) {
    this.lots = lots;
  }

  @Override
  public Link toTheLots(UUID userId) {
    return Link.of(lotsOf(userId, null), "lots");
  }

  @Override
  public Link toTheLot(UUID lotId, LinkRelation relation) {
    return Link.of(lotOf(lotId), relation);
  }

  @Override
  public String toTheCreateForm(UUID userId, UUID listingId) {
    return createFormOf(userId, listingId);
  }

  @Override
  public List<String> toTheOffersOf(UUID listingId) {
    return lots.findOffersOf(listingId).stream().map(LotFeatureLinks::lotOf).toList();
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

  /** An absent listing adds no query parameter: the form then shows the listings of the user. */
  static String createFormOf(UUID userId, UUID listingId) {
    return linkTo(methodOn(LotCreateFormController.class).form(userId, listingId, null, null, null))
        .toUri()
        .toString();
  }

  static String lotOf(UUID lotId) {
    return linkTo(LotController.class, lotId).toUri().toString();
  }

  static String editFormOf(UUID lotId) {
    return linkTo(methodOn(LotEditFormController.class).form(lotId, null, null, null))
        .toUri()
        .toString();
  }

  static String itemOf(UUID lotId, UUID listingId) {
    return linkTo(methodOn(LotItemController.class).remove(lotId, listingId, null, null))
        .toUri()
        .toString();
  }

  /**
   * The URI template of the items of a lot (RFC 6570, section 3.2.6). A link to the handler with no
   * id would keep the regular expression of the mapping, which is no template.
   */
  static String itemTemplateOf(UUID lotId) {
    return UriTemplate.of(
            linkTo(LotController.class, lotId).slash(LotItemController.ITEMS).toString(),
            new TemplateVariables(TemplateVariable.segment("listingId")))
        .toString();
  }
}
