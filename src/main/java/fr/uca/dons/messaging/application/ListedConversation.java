package fr.uca.dons.messaging.application;

import fr.uca.dons.messaging.domain.Conversation;
import java.util.UUID;

/**
 * A conversation and what a page shows of its participants and its subject. The listing title is
 * null when the subject is no listing, or a listing that its donor deleted.
 */
public record ListedConversation(
    Conversation conversation, String donorName, String takerName, String listingTitle) {

  public String nameOfTheOtherParticipant(UUID participantId) {
    return conversation.donorId().equals(participantId) ? takerName : donorName;
  }
}
