package fr.uca.dons.messaging.domain;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Req;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ConversationTest {

  private static final UUID DONOR = UUID.fromString("0f3d6a2e-91b4-4c57-8e2a-6b1f0d9c7e35");
  private static final UUID TAKER = UUID.fromString("71b5d9c3-2e4a-4f86-a0d7-9c3e1b5f7a42");
  private static final UUID OTHER_USER = UUID.fromString("c8e2f4a6-5d1b-4b39-8f7e-0a6c2d4e8b53");
  private static final Instant CREATED_AT = Instant.parse("2026-12-01T10:00:00Z");

  private static final Conversation CONVERSATION =
      new Conversation(
          UUID.fromString("3a7c1e5d-8b2f-4d6a-9e0c-4f1b7d3a5c21"),
          new Subject.OfListing(UUID.fromString("5b0e8a52-7a43-4f0e-9b8c-2f6d1c3e4a10")),
          DONOR,
          TAKER,
          CREATED_AT,
          CREATED_AT,
          0L);

  @Test
  @Req("F-12")
  void countsItsDonorAsAParticipant() {
    assertThat(CONVERSATION.hasParticipant(DONOR)).isTrue();
  }

  @Test
  @Req("F-12")
  void countsItsTakerAsAParticipant() {
    assertThat(CONVERSATION.hasParticipant(TAKER)).isTrue();
  }

  @Test
  @Req("F-12")
  void countsNoOtherUserAsAParticipant() {
    assertThat(CONVERSATION.hasParticipant(OTHER_USER)).isFalse();
  }
}
