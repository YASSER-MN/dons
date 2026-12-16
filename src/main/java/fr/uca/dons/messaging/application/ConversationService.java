package fr.uca.dons.messaging.application;

import fr.uca.dons.listing.application.ListingService;
import fr.uca.dons.listing.domain.Listing;
import fr.uca.dons.messaging.domain.Conversation;
import fr.uca.dons.messaging.domain.Message;
import fr.uca.dons.messaging.domain.Subject;
import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.social.application.LotService;
import fr.uca.dons.social.domain.Lot;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ConversationService {

  /** What the subject fixes for a new conversation. Only a listing is given, never a lot. */
  private record Opening(UUID donorId, UUID takerId, boolean given) {}

  private final ConversationRepository conversations;
  private final MessageRepository messages;
  private final ListingService listings;
  private final LotService lots;
  private final Clock clock;

  ConversationService(
      ConversationRepository conversations,
      MessageRepository messages,
      ListingService listings,
      LotService lots,
      Clock clock) {
    this.conversations = conversations;
    this.messages = messages;
    this.listings = listings;
    this.lots = lots;
    this.clock = clock;
  }

  /** The conversation is read back: the database rounds its instants. */
  @Transactional
  public ListedConversation create(CurrentUser starter, Subject subject, String text) {
    Opening opening = openingOf(starter, subject);
    if (opening.donorId().equals(opening.takerId())) {
      throw new ConversationRefusal.OwnSubject();
    }
    if (conversations.findIdOf(subject, opening.takerId()).isPresent()) {
      throw new ConversationRefusal.AlreadyExists();
    }
    if (opening.given()) {
      throw new ConversationRefusal.GivenListing();
    }
    Instant now = clock.instant();
    Conversation conversation =
        new Conversation(
            UUID.randomUUID(), subject, opening.donorId(), opening.takerId(), now, now, 0);
    Message firstMessage =
        new Message(UUID.randomUUID(), conversation.id(), starter.id(), text, now);
    try {
      conversations.add(conversation, firstMessage);
    } catch (DuplicateKeyException refused) {
      // Another request can commit the same conversation between the check above and this insert.
      throw new ConversationRefusal.AlreadyExists();
    }
    return conversations.find(conversation.id()).orElseThrow();
  }

  /**
   * The id of the conversation that refuses a second one with {@link
   * ConversationRefusal.AlreadyExists}. Empty when the lot was deleted meanwhile.
   */
  @Transactional(readOnly = true)
  public Optional<UUID> findExisting(CurrentUser starter, Subject subject) {
    Optional<UUID> takerId =
        switch (subject) {
          case Subject.OfListing about -> Optional.of(starter.id());
          case Subject.OfLot about ->
              lots.findReadable(starter, about.lotId()).map(lot -> takerOf(lot, starter));
        };
    return takerId.flatMap(id -> conversations.findIdOf(subject, id));
  }

  @Transactional(readOnly = true)
  public ListedConversation find(CurrentUser reader, UUID conversationId) {
    return conversations
        .find(conversationId)
        .filter(listed -> listed.conversation().hasParticipant(reader.id()))
        .orElseThrow(ConversationRefusal.NotFound::new);
  }

  @Transactional(readOnly = true)
  public ConversationPage list(
      CurrentUser user, UUID ownerId, ConversationCursor cursor, int size) {
    if (!ownerId.equals(user.id())) {
      throw new ConversationRefusal.NotFound();
    }
    return conversations.list(ownerId, cursor, size);
  }

  @Transactional(readOnly = true)
  public MessagePage listMessages(
      CurrentUser reader, UUID conversationId, MessageCursor cursor, int size) {
    find(reader, conversationId);
    return messages.list(conversationId, cursor, size);
  }

  @Transactional(readOnly = true)
  public ListedMessage findMessage(CurrentUser reader, UUID conversationId, UUID messageId) {
    find(reader, conversationId);
    return messages.find(conversationId, messageId).orElseThrow(ConversationRefusal.NotFound::new);
  }

  /**
   * The caller found the conversation with {@link #find}, which refuses a third user. One whose
   * subject is given or deleted stays open.
   */
  @Transactional
  public ListedMessage send(CurrentUser author, Conversation conversation, String text) {
    Message message =
        new Message(UUID.randomUUID(), conversation.id(), author.id(), text, clock.instant());
    messages.add(message);
    return messages.find(conversation.id(), message.id()).orElseThrow();
  }

  private Opening openingOf(CurrentUser starter, Subject subject) {
    return switch (subject) {
      case Subject.OfListing about -> {
        Listing listing =
            listings.findLive(about.listingId()).orElseThrow(ConversationRefusal.NotFound::new);
        yield new Opening(listing.donorId(), starter.id(), listing.given());
      }
      case Subject.OfLot about -> {
        Lot lot =
            lots.lockReadable(starter, about.lotId())
                .orElseThrow(ConversationRefusal.NotFound::new);
        yield new Opening(lot.donorId(), takerOf(lot, starter), false);
      }
    };
  }

  private static UUID takerOf(Lot lot, CurrentUser starter) {
    return lot.isOffer() ? starter.id() : lot.creatorId();
  }
}
