package fr.uca.dons.search.web;

import fr.uca.dons.shared.web.Pagination;
import java.util.List;

/** One page of the notifications of a user, newest first. Its text form feeds the entity tag. */
record NotificationsView(String self, Pagination pagination, List<NotificationView> items) {}
