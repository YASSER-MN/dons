package fr.uca.dons.shared.web;

import java.util.UUID;
import org.springframework.hateoas.Link;

/** The links to the conversations. The feature that owns the conversations builds them. */
public interface ConversationLinks {

  /** The conversations of one user: the relation `conversations`. Only that user can follow it. */
  Link toTheConversations(UUID userId);

  /** The form that starts a conversation with the donor of a listing. */
  String toTheFormAboutListing(UUID listingId);

  /** The form that starts a conversation about a lot: between its donor and its taker. */
  String toTheFormAboutLot(UUID lotId);
}
