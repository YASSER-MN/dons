package fr.uca.dons.messaging.web;

import fr.uca.dons.shared.web.MultiLineText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/** What a new conversation is about and its first message. The server sets the participants. */
record ConversationInput(
    UUID listing,
    UUID lot,
    @NotBlank @Size(max = ConversationInput.TEXT_MAX_LENGTH) @MultiLineText String text) {

  static final int TEXT_MAX_LENGTH = 4000;

  ConversationInput {
    text = normalized(text);
  }

  /**
   * A browser submits each line break of a {@code textarea} as CRLF, but its {@code maxlength}
   * counts one character: the size rule must count the same.
   */
  static String normalized(String text) {
    return text == null ? null : text.strip().replace("\r\n", "\n");
  }
}
