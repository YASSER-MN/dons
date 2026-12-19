package fr.uca.dons.shared.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import java.util.Collection;
import java.util.List;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.LinkRelation;
import org.springframework.hateoas.Links;
import org.springframework.hateoas.mediatype.hal.CurieProvider;
import org.springframework.hateoas.mediatype.hal.HalLinkRelation;
import org.springframework.stereotype.Component;

/**
 * Gives each relation that is not registered the prefix of the application. The curie leads to the
 * page of the relation, on the host and under the context path of the current request.
 */
@Component
class RelationCuries implements CurieProvider {

  private static final String PREFIX = "dons";

  @Override
  public HalLinkRelation getNamespacedRelFrom(Link link) {
    return getNamespacedRelFor(link.getRel());
  }

  @Override
  public HalLinkRelation getNamespacedRelFor(LinkRelation relation) {
    return HalLinkRelation.CURIES.isSameAs(relation)
        ? HalLinkRelation.CURIES
        : HalLinkRelation.of(relation).curieIfUncuried(PREFIX);
  }

  @Override
  public Collection<?> getCurieInformation(Links links) {
    return List.of(definition());
  }

  Link definition() {
    return linkTo(methodOn(RelationController.class).page(null, null, null, null))
        .withRel(HalLinkRelation.CURIES)
        .withName(PREFIX);
  }
}
