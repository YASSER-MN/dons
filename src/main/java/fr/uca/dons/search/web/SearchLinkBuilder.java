package fr.uca.dons.search.web;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import fr.uca.dons.search.application.NotificationCursor;
import fr.uca.dons.search.application.SearchCursor;
import fr.uca.dons.shared.web.PageLinks;
import fr.uca.dons.shared.web.SearchLinks;
import java.util.UUID;
import org.springframework.hateoas.Link;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

@Component
class SearchLinkBuilder implements SearchLinks {

  @Override
  public Link toTheSearches(UUID userId) {
    return Link.of(searchesOf(userId, null), "searches");
  }

  @Override
  public Link toTheNotifications(UUID userId) {
    return Link.of(notificationsOf(userId, null), "notifications");
  }

  @Override
  public String toTheSaveForm(UUID userId, MultiValueMap<String, String> query) {
    return createFormOf(userId, query);
  }

  static String searchOf(UUID ownerId, UUID searchId) {
    return linkTo(SearchesController.class, ownerId).slash(searchId).toUri().toString();
  }

  static String notificationsOf(UUID ownerId, NotificationCursor cursor) {
    return PageLinks.addressOf(
        cursor,
        NotificationCursor::direction,
        NotificationCursorToken::write,
        (after, before) ->
            linkTo(
                    methodOn(NotificationsController.class)
                        .page(ownerId, after, before, null, null, null, null))
                .toUri()
                .toString());
  }

  static String notificationOf(UUID ownerId, UUID searchId, UUID listingId) {
    return linkTo(NotificationsController.class, ownerId)
        .slash(searchId)
        .slash(listingId)
        .toUri()
        .toString();
  }

  static String editFormOf(UUID ownerId, UUID searchId) {
    return linkTo(
            methodOn(SearchEditFormController.class).form(ownerId, searchId, null, null, null))
        .toUri()
        .toString();
  }

  /** The empty form: no filter in its query. */
  static String createFormOf(UUID ownerId) {
    return createFormOf(ownerId, new LinkedMultiValueMap<>());
  }

  private static String createFormOf(UUID ownerId, MultiValueMap<String, String> query) {
    return linkTo(methodOn(SearchCreateFormController.class).form(ownerId, query, null, null, null))
        .toUri()
        .toString();
  }

  static String searchesOf(UUID ownerId, SearchCursor cursor) {
    return PageLinks.addressOf(
        cursor,
        SearchCursor::direction,
        SearchCursorToken::write,
        (after, before) ->
            linkTo(
                    methodOn(SearchesController.class)
                        .page(ownerId, after, before, null, null, null, null))
                .toUri()
                .toString());
  }
}
