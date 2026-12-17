package fr.uca.dons.messaging.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import fr.uca.dons.messaging.application.ConversationCursor;
import fr.uca.dons.shared.PageDirection;
import fr.uca.dons.support.TestConversations;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;

class ConversationCursorTokenTest {

  private static final UUID CONVERSATION = UUID.fromString(TestConversations.ABOUT_A_LISTING_ID);

  // With microseconds, the precision of the column: a coarser token would move the edge.
  private static final Instant LAST_MESSAGE_AT = Instant.parse("2026-12-13T10:00:00.123456Z");

  @Test
  void readsTheTokenThatItWrites() {
    String token =
        ConversationCursorToken.write(
            new ConversationCursor(LAST_MESSAGE_AT, CONVERSATION, PageDirection.AFTER));

    assertThat(ConversationCursorToken.read(null, token))
        .isEqualTo(new ConversationCursor(LAST_MESSAGE_AT, CONVERSATION, PageDirection.BEFORE));
  }

  @Test
  void readsNoCursorForTheFirstPage() {
    assertThat(ConversationCursorToken.read(null, null)).isNull();
  }

  @Test
  void refusesATokenThatNamesNoConversation() {
    String token =
        Base64.getUrlEncoder()
            .withoutPadding()
            .encodeToString("2026-12-13T10:00:00Z".getBytes(StandardCharsets.UTF_8));

    assertThatThrownBy(() -> ConversationCursorToken.read(token, null))
        .isInstanceOfSatisfying(
            ErrorResponseException.class,
            refusal -> assertThat(refusal.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
  }
}
