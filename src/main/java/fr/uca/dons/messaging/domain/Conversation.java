package fr.uca.dons.messaging.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * The messages of two users about one subject: its donor and a taker. The subject is null once the
 * lot that it was is deleted.
 */
public record Conversation(
    UUID id,
    Subject subject,
    UUID donorId,
    UUID takerId,
    Instant createdAt,
    Instant lastMessageAt,
    long version) {

  public boolean hasParticipant(UUID userId) {
    return donorId.equals(userId) || takerId.equals(userId);
  }
}
