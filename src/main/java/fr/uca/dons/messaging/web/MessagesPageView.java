package fr.uca.dons.messaging.web;

import fr.uca.dons.shared.web.Pagination;
import java.util.List;

record MessagesPageView(
    String self,
    String conversation,
    String replyForm,
    Pagination pagination,
    List<MessagePageView> items) {}
