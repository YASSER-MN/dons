package fr.uca.dons.messaging.web;

import fr.uca.dons.shared.web.Pagination;
import java.util.List;

/**
 * One page of the messages of a conversation, the newest first. Its text form feeds the entity tag.
 */
record MessagesView(String self, Pagination pagination, List<MessageView> items) {}
