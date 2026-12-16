package fr.uca.dons.messaging.web;

import fr.uca.dons.shared.web.Pagination;
import java.util.List;

record ConversationsPageView(
    String self, Pagination pagination, List<ConversationPageView> items) {}
