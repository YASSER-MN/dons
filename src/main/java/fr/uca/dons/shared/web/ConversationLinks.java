package fr.uca.dons.shared.web;

import java.util.UUID;
import org.springframework.hateoas.Link;

/** The links to the conversations. The feature that owns the conversations builds them. */
public interface ConversationLinks {

  /** The conversations of one user: the relation `conversations`. Only that user can follow it. */
  Link toTheConversations(UUID userId);
}
