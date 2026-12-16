package fr.uca.dons.messaging.web;

import fr.uca.dons.messaging.domain.Subject;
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
    text = text == null ? null : text.strip();
  }

  boolean namesOneSubject() {
    return (listing == null) != (lot == null);
  }

  Subject subject() {
    return listing == null ? new Subject.OfLot(lot) : new Subject.OfListing(listing);
  }
}
