package fr.uca.dons.messaging.domain;

import java.time.Instant;
import java.util.UUID;

public record Message(
    UUID id, UUID conversationId, UUID authorId, String text, Instant createdAt) {}
