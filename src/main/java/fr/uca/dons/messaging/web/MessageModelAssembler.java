package fr.uca.dons.messaging.web;

import fr.uca.dons.messaging.application.ListedMessage;
import fr.uca.dons.messaging.domain.Message;
import fr.uca.dons.shared.web.AccountLinks;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.stereotype.Component;

@Component
class MessageModelAssembler {

  private final AccountLinks accountLinks;

  MessageModelAssembler(AccountLinks accountLinks) {
    this.accountLinks = accountLinks;
  }

  MessageView toView(ListedMessage listed) {
    Message message = listed.message();
    return new MessageView(
        MessageLinks.messageOf(message.conversationId(), message.id()),
        message.text(),
        message.createdAt(),
        accountLinks.ofTheProfile(message.authorId()).toString(),
        MessageLinks.messagesOf(message.conversationId(), null));
  }

  MessagePageView toPageView(ListedMessage listed) {
    return new MessagePageView(
        toView(listed), listed.authorName(), listed.message().text().lines().toList());
  }

  EntityModel<MessageView> toModel(MessageView view) {
    return EntityModel.of(
        view,
        Link.of(view.self()),
        Link.of(view.author(), IanaLinkRelations.AUTHOR),
        Link.of(view.collection(), IanaLinkRelations.COLLECTION));
  }
}
