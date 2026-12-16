package fr.uca.dons.messaging.web;

import java.util.List;

/** One form when the request names a subject, else none: the page then leads to the listings. */
record ConversationFormView(String listings, List<Form> form) {

  /**
   * The listing title has one element for a listing and none for a lot. The existing conversation
   * has one element when it refuses the text.
   */
  record Form(
      String action,
      String subject,
      List<String> listingTitle,
      String donor,
      String text,
      int textMaxLength,
      List<String> existingConversation,
      boolean hasErrors,
      List<String> errors) {}
}
