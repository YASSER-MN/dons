package fr.uca.dons.search.application;

import fr.uca.dons.search.domain.Notification;
import java.util.List;

/** One page of notifications, newest first, and whether notifications follow and precede it. */
public record NotificationPage(
    List<Notification> notifications, boolean hasNext, boolean hasPrevious) {

  public NotificationPage {
    notifications = List.copyOf(notifications);
  }
}
