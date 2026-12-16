package fr.uca.dons.social.web;

import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.AccountLinks;
import fr.uca.dons.shared.web.ListingLinks;
import fr.uca.dons.social.domain.Lot;
import fr.uca.dons.social.domain.LotItem;
import java.util.List;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.mediatype.hal.HalModelBuilder;
import org.springframework.stereotype.Component;

@Component
class LotModelAssembler {

  private final ListingLinks listingLinks;
  private final AccountLinks accountLinks;

  LotModelAssembler(ListingLinks listingLinks, AccountLinks accountLinks) {
    this.listingLinks = listingLinks;
    this.accountLinks = accountLinks;
  }

  LotView toView(Lot lot, CurrentUser viewer) {
    return new LotView(
        LotFeatureLinks.lotOf(lot.id()),
        lot.isOffer() ? "offer" : "request",
        lot.createdAt(),
        accountLinks.ofTheProfile(lot.donorId()).toString(),
        lot.isCreatorOrDonor(viewer.id())
            ? List.of(LotFeatureLinks.lotsOf(viewer.id(), null))
            : List.of(),
        lot.items().stream().map(this::toItemView).toList());
  }

  RepresentationModel<EntityModel<LotView>> toModel(LotView view) {
    return HalModelBuilder.halModelOf(view)
        .embed(
            view.items().stream().map(item -> EntityModel.of(item, Link.of(item.self()))).toList(),
            IanaLinkRelations.ITEM)
        .links(List.of(Link.of(view.self()), Link.of(view.author(), IanaLinkRelations.AUTHOR)))
        .links(
            view.collection().stream()
                .map(url -> Link.of(url, IanaLinkRelations.COLLECTION))
                .toList())
        .build();
  }

  private LotItemView toItemView(LotItem item) {
    return new LotItemView(
        listingLinks.toTheListing(item.listingId(), IanaLinkRelations.ITEM).getHref(),
        item.title(),
        item.given());
  }
}
