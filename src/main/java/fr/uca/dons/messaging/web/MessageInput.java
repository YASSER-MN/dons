package fr.uca.dons.messaging.web;

import fr.uca.dons.shared.web.MultiLineText;
import fr.uca.dons.shared.web.MultiLineTexts;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The text of a message. The server sets its author and its date. */
record MessageInput(
    @NotBlank @Size(max = ConversationInput.TEXT_MAX_LENGTH) @MultiLineText String text) {

  MessageInput {
    text = MultiLineTexts.normalized(text);
  }
}
