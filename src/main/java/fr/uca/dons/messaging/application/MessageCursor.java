package fr.uca.dons.messaging.application;

import fr.uca.dons.shared.PageDirection;
import java.time.Instant;
import java.util.UUID;

public record MessageCursor(Instant createdAt, UUID id, PageDirection direction) {}
