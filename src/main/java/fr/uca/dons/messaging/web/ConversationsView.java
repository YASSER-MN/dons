package fr.uca.dons.messaging.web;

import fr.uca.dons.shared.web.Pagination;
import java.util.List;

/**
 * One page of the conversations of a user, the newest message first. Its text form feeds the entity
 * tag.
 */
record ConversationsView(String self, Pagination pagination, List<ConversationView> items) {}
