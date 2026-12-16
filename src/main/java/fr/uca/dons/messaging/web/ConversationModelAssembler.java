package fr.uca.dons.messaging.web;

import fr.uca.dons.messaging.application.ConversationStart;
import fr.uca.dons.messaging.application.ListedConversation;
import fr.uca.dons.messaging.domain.Conversation;
import fr.uca.dons.messaging.domain.Subject;
import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.web.AccountLinks;
import fr.uca.dons.shared.web.ListingLinks;
import fr.uca.dons.shared.web.LotLinks;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.LinkRelation;
import org.springframework.stereotype.Component;

@Component
class ConversationModelAssembler {

  private static final LinkRelation TAKER = LinkRelation.of("taker");
  private static final LinkRelation MESSAGES = LinkRelation.of("messages");

  private final ListingLinks listingLinks;
  private final LotLinks lotLinks;
  private final AccountLinks accountLinks;

  ConversationModelAssembler(
      ListingLinks listingLinks, LotLinks lotLinks, AccountLinks accountLinks) {
    this.listingLinks = listingLinks;
    this.lotLinks = lotLinks;
    this.accountLinks = accountLinks;
  }

  ConversationView toView(ListedConversation listed, CurrentUser reader) {
    Conversation conversation = listed.conversation();
    return new ConversationView(
        ConversationFeatureLinks.conversationOf(conversation.id()),
        conversation.createdAt(),
        conversation.lastMessageAt(),
        accountLinks.ofTheProfile(conversation.donorId()).toString(),
        accountLinks.ofTheProfile(conversation.takerId()).toString(),
        subjectOf(listed),
        MessageLinks.messagesOf(conversation.id(), null),
        ConversationFeatureLinks.conversationsOf(reader.id(), null));
  }

  ConversationPageView toPageView(ListedConversation listed, CurrentUser reader) {
    return new ConversationPageView(
        toView(listed, reader),
        listed.donorName(),
        listed.takerName(),
        listed.conversation().subject() instanceof Subject.OfListing ? "listing" : "lot",
        Stream.ofNullable(listed.listingTitle()).toList(),
        MessageLinks.formOf(listed.conversation().id()));
  }

  ConversationFormView toPageWithNoForm() {
    return new ConversationFormView(listingLinks.toTheListings().getHref(), List.of());
  }

  ConversationFormView toForm(
      Subject subject,
      ConversationStart start,
      String text,
      Optional<String> existingConversation,
      List<String> errors) {
    ConversationFormView.Form form =
        new ConversationFormView.Form(
            ConversationFeatureLinks.formAbout(subject),
            urlOf(subject),
            Stream.ofNullable(start.listingTitle()).toList(),
            accountLinks.ofTheProfile(start.donorId()).toString(),
            text,
            ConversationInput.TEXT_MAX_LENGTH,
            existingConversation.stream().toList(),
            !errors.isEmpty(),
            errors);
    return new ConversationFormView(listingLinks.toTheListings().getHref(), List.of(form));
  }

  EntityModel<ConversationView> toModel(ConversationView view) {
    EntityModel<ConversationView> model =
        EntityModel.of(
            view,
            Link.of(view.self()),
            Link.of(view.donor(), AccountLinks.DONOR),
            Link.of(view.taker(), TAKER),
            Link.of(view.messages(), MESSAGES),
            Link.of(view.collection(), IanaLinkRelations.COLLECTION));
    view.about().forEach(url -> model.add(Link.of(url, IanaLinkRelations.ABOUT)));
    return model;
  }

  /** One URL, or none once the listing or the lot is deleted. */
  private List<String> subjectOf(ListedConversation listed) {
    return switch (listed.conversation().subject()) {
      case null -> List.of();
      case Subject.OfListing about when listed.listingTitle() == null -> List.of();
      case Subject subject -> List.of(urlOf(subject));
    };
  }

  private String urlOf(Subject subject) {
    return switch (subject) {
      case Subject.OfListing about ->
          listingLinks.toTheListing(about.listingId(), IanaLinkRelations.ABOUT).getHref();
      case Subject.OfLot about ->
          lotLinks.toTheLot(about.lotId(), IanaLinkRelations.ABOUT).getHref();
    };
  }
}
