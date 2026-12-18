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
import java.util.function.BiFunction;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class ConversationService {

  /** What the subject fixes for a new conversation. Only a listing is given, never a lot. */
  private record Opening(UUID donorId, UUID takerId, boolean given, String listingTitle) {}

  private final ConversationRepository conversations;
  private final MessageRepository messages;
  private final ListingService listings;
  private final LotService lots;
  private final Clock clock;
  private final TransactionTemplate savepoint;

  ConversationService(
      ConversationRepository conversations,
      MessageRepository messages,
      ListingService listings,
      LotService lots,
      Clock clock,
      PlatformTransactionManager transactions) {
    this.conversations = conversations;
    this.messages = messages;
    this.listings = listings;
    this.lots = lots;
    this.clock = clock;
    this.savepoint = new TransactionTemplate(transactions);
    this.savepoint.setPropagationBehavior(TransactionDefinition.PROPAGATION_NESTED);
  }

  /**
   * The conversation is read back: the names and the title that a page shows are in other tables.
   */
  @Transactional
  public ListedConversation create(CurrentUser starter, Subject subject, String text) {
    Opening opening = openingOf(starter, subject, lots::lockReadable);
    requireNoConflict(subject, opening);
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

  /** The start of a conversation that {@link #create} would not refuse now. */
  @Transactional(readOnly = true)
  public ConversationStart findNewStart(CurrentUser starter, Subject subject) {
    Opening opening = openingOf(starter, subject, lots::findReadable);
    requireNoConflict(subject, opening);
    return new ConversationStart(opening.donorId(), opening.listingTitle());
  }

  /**
   * The start also when a {@link ConversationRefusal.Conflict} forbids it: the user who sent a
   * refused text gets it back beside its subject.
   */
  @Transactional(readOnly = true)
  public ConversationStart findStart(CurrentUser starter, Subject subject) {
    Opening opening = openingOf(starter, subject, lots::findReadable);
    return new ConversationStart(opening.donorId(), opening.listingTitle());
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

  /** A conversation whose subject is given or deleted stays open. */
  @Transactional
  public ListedMessage send(CurrentUser author, UUID conversationId, String text) {
    find(author, conversationId);
    return store(UUID.randomUUID(), conversationId, author, text);
  }

  /**
   * A browser can post one form twice, also at the same time: the second post gets the message of
   * the first. The message id comes from the client, so it never gives access to the message of
   * another author and never blocks a new text.
   */
  @Transactional
  public ListedMessage sendOnce(
      CurrentUser author, UUID conversationId, UUID messageId, String text) {
    find(author, conversationId);
    messages.lockConversation(conversationId);
    return messages
        .find(conversationId, messageId)
        .filter(sent -> sent.message().authorId().equals(author.id()))
        .filter(sent -> sent.message().text().equals(text))
        .orElseGet(() -> storeWithAFreeId(messageId, conversationId, author, text));
  }

  /**
   * The id can be taken in another conversation, which the lock does not cover. After a refused
   * insert, PostgreSQL refuses every statement until a rollback to a savepoint set before it.
   */
  private ListedMessage storeWithAFreeId(
      UUID messageId, UUID conversationId, CurrentUser author, String text) {
    try {
      return savepoint.execute(status -> store(messageId, conversationId, author, text));
    } catch (DuplicateKeyException taken) {
      return store(UUID.randomUUID(), conversationId, author, text);
    }
  }

  private ListedMessage store(UUID id, UUID conversationId, CurrentUser author, String text) {
    messages.add(new Message(id, conversationId, author.id(), text, clock.instant()));
    return messages.find(conversationId, id).orElseThrow();
  }

  private Opening openingOf(
      CurrentUser starter, Subject subject, BiFunction<CurrentUser, UUID, Optional<Lot>> readLot) {
    Opening opening =
        switch (subject) {
          case Subject.OfListing about -> {
            Listing listing =
                listings
                    .findLive(about.listingId())
                    .orElseThrow(() -> refusalOfTheMissing(about.listingId()));
            yield new Opening(listing.donorId(), starter.id(), listing.given(), listing.title());
          }
          case Subject.OfLot about -> {
            Lot lot =
                readLot
                    .apply(starter, about.lotId())
                    .orElseThrow(ConversationRefusal.NotFound::new);
            yield new Opening(lot.donorId(), takerOf(lot, starter), false, null);
          }
        };
    if (opening.donorId().equals(opening.takerId())) {
      throw new ConversationRefusal.OwnSubject();
    }
    return opening;
  }

  private ConversationRefusal refusalOfTheMissing(UUID listingId) {
    return listings.findDonorOf(listingId).isPresent()
        ? new ConversationRefusal.DeletedListing()
        : new ConversationRefusal.NotFound();
  }

  /** The existing conversation comes first: it stays open when its listing is given. */
  private void requireNoConflict(Subject subject, Opening opening) {
    if (conversations.findIdOf(subject, opening.takerId()).isPresent()) {
      throw new ConversationRefusal.AlreadyExists();
    }
    if (opening.given()) {
      throw new ConversationRefusal.GivenListing();
    }
  }

  private static UUID takerOf(Lot lot, CurrentUser starter) {
    return lot.isOffer() ? starter.id() : lot.creatorId();
  }
}
