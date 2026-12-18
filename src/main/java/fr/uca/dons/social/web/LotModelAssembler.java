package fr.uca.dons.social.web;

import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.AccountLinks;
import fr.uca.dons.shared.web.ConversationLinks;
import fr.uca.dons.shared.web.ListingLinks;
import fr.uca.dons.shared.web.Representations;
import fr.uca.dons.social.domain.Lot;
import fr.uca.dons.social.domain.LotItem;
import java.util.List;
import java.util.UUID;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.LinkRelation;
import org.springframework.hateoas.RepresentationModel;
import org.springframework.hateoas.mediatype.Affordances;
import org.springframework.hateoas.mediatype.hal.HalModelBuilder;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;

@Component
class LotModelAssembler {

  private static final LinkRelation LOT_ITEM = LinkRelation.of("lot-item");

  private final ListingLinks listingLinks;
  private final AccountLinks accountLinks;
  private final ConversationLinks conversationLinks;

  LotModelAssembler(
      ListingLinks listingLinks, AccountLinks accountLinks, ConversationLinks conversationLinks) {
    this.listingLinks = listingLinks;
    this.accountLinks = accountLinks;
    this.conversationLinks = conversationLinks;
  }

  LotView toView(Lot lot, CurrentUser viewer) {
    boolean isCreator = lot.isCreatedBy(viewer.id());
    return new LotView(
        LotFeatureLinks.lotOf(lot.id()),
        lot.isOffer() ? "offer" : "request",
        lot.createdAt(),
        accountLinks.ofTheProfile(lot.creatorId()).toString(),
        accountLinks.ofTheProfile(lot.donorId()).toString(),
        lot.isCreatorOrDonor(viewer.id())
            ? List.of(LotFeatureLinks.lotsOf(viewer.id(), null))
            : List.of(),
        isCreator ? List.of(LotFeatureLinks.itemTemplateOf(lot.id())) : List.of(),
        isCreator ? List.of(LotFeatureLinks.editFormOf(lot.id())) : List.of(),
        lot.isOffer() && isCreator
            ? List.of()
            : List.of(conversationLinks.toTheFormAboutLot(lot.id())),
        lot.items().stream().map(item -> toItemView(lot.id(), item)).toList(),
        isCreator,
        Representations.pageAlternate(isCreator).toString());
  }

  LotPageView toPageView(LotView view) {
    return view.collection().stream()
        .findFirst()
        .map(lots -> new LotPageView(view, lots, "lot.collection"))
        .orElseGet(() ->
            new LotPageView(view, listingLinks.toTheListings().getHref(), "listing.collection"));
  }

  LotItemView toItemView(UUID lotId, LotItem item) {
    return new LotItemView(
        LotFeatureLinks.itemOf(lotId, item.listingId()),
        listingLinks.toTheListing(item.listingId(), IanaLinkRelations.RELATED).getHref(),
        item.title(),
        item.given());
  }

  RepresentationModel<EntityModel<LotView>> toModel(LotView view) {
    Link self = Link.of(view.self());
    return withItems(view, view.hasTemplates() ? withTheDeletion(self) : self)
        .links(view.itemTemplate().stream().map(url -> Link.of(url, LOT_ITEM)).toList())
        .build();
  }

  /** A template acts on the document that holds it, so a page of lots carries none of its lots. */
  RepresentationModel<EntityModel<LotView>> toEmbeddedModel(LotView view) {
    return withItems(view, Link.of(view.self())).build();
  }

  EntityModel<LotItemView> toItemModel(UUID lotId, LotItemView view, boolean hasTemplates) {
    Link self = Link.of(view.self());
    return EntityModel.of(
        view,
        hasTemplates ? withTheDeletion(self) : self,
        Link.of(LotFeatureLinks.lotOf(lotId), IanaLinkRelations.COLLECTION),
        Link.of(view.listing(), IanaLinkRelations.RELATED));
  }

  private static Link withTheDeletion(Link self) {
    return Affordances.of(self).afford(HttpMethod.DELETE).toLink();
  }

  private static HalModelBuilder withItems(LotView view, Link self) {
    return HalModelBuilder.halModelOf(view)
        .embed(
            view.items().stream()
                .map(item ->
                    EntityModel.of(
                        item,
                        Link.of(item.self()),
                        Link.of(item.listing(), IanaLinkRelations.RELATED)))
                .toList(),
            IanaLinkRelations.ITEM)
        .links(
            List.of(
                self,
                Link.of(view.author(), IanaLinkRelations.AUTHOR),
                Link.of(view.donor(), AccountLinks.DONOR)))
        .links(
            view.collection().stream()
                .map(url -> Link.of(url, IanaLinkRelations.COLLECTION))
                .toList());
  }
}
