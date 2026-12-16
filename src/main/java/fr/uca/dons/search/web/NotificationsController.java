package fr.uca.dons.search.web;

import static fr.uca.dons.shared.PageDirection.AFTER;
import static fr.uca.dons.shared.PageDirection.BEFORE;

import fr.uca.dons.search.application.NotificationCursor;
import fr.uca.dons.search.application.NotificationPage;
import fr.uca.dons.search.application.NotificationService;
import fr.uca.dons.search.domain.Notification;
import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.shared.PageDirection;
import fr.uca.dons.shared.web.AtomFeeds;
import fr.uca.dons.shared.web.Credentials;
import fr.uca.dons.shared.web.Pagination;
import fr.uca.dons.shared.web.PathPatterns;
import fr.uca.dons.shared.web.RepresentationHeaders;
import fr.uca.dons.shared.web.Representations;
import fr.uca.dons.shared.web.Validators;
import jakarta.servlet.http.HttpServletResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.springframework.hateoas.CollectionModel;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.web.HttpMediaTypeNotAcceptableException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.servlet.ModelAndView;

@Controller
@RequestMapping("/users/{id:" + PathPatterns.UUID + "}/notifications")
class NotificationsController {

  private final NotificationService notifications;
  private final NotificationModelAssembler assembler;
  private final Representations representations;
  private final Validators validators;

  NotificationsController(
      NotificationService notifications,
      NotificationModelAssembler assembler,
      Representations representations,
      Validators validators) {
    this.notifications = notifications;
    this.assembler = assembler;
    this.representations = representations;
    this.validators = validators;
  }

  @GetMapping(produces = MediaType.TEXT_HTML_VALUE)
  ModelAndView page(
      @PathVariable UUID id,
      @RequestParam(required = false) String after,
      @RequestParam(required = false) String before,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request,
      HttpServletResponse response) {
    NotificationCursor cursor = NotificationCursorToken.read(after, before);
    NotificationPage page =
        SearchRefusals.lookUp(() -> notifications.list(user, id, cursor, Pagination.PAGE_SIZE));
    String self = SearchLinkBuilder.notificationsOf(id, cursor);
    NotificationsPageView view =
        new NotificationsPageView(
            self,
            pagination(id, page),
            page.notifications().stream().map(found -> assembler.toPageItem(id, found)).toList());
    RepresentationHeaders.describe(
        response, locale, Credentials.PRIVATE_POLICY, self, MediaTypes.HAL_JSON_VALUE);
    response.addHeader(
        HttpHeaders.LINK,
        RepresentationHeaders.alternate(self, MediaType.APPLICATION_ATOM_XML_VALUE));
    if (request.checkNotModified(validators.weak(0, view, MediaType.TEXT_HTML, locale))) {
      return null;
    }
    return new ModelAndView("search/notifications", Map.of("page", view));
  }

  /** The same page as an Atom feed. */
  @GetMapping(produces = MediaType.APPLICATION_ATOM_XML_VALUE)
  ModelAndView feed(
      @PathVariable UUID id,
      @RequestParam(required = false) String after,
      @RequestParam(required = false) String before,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request,
      HttpServletResponse response) {
    NotificationCursor cursor = NotificationCursorToken.read(after, before);
    NotificationPage page =
        SearchRefusals.lookUp(() -> notifications.list(user, id, cursor, Pagination.PAGE_SIZE));
    NotificationFeedView feed =
        assembler.toFeed(
            id,
            SearchLinkBuilder.notificationsOf(id, cursor),
            page.notifications(),
            pagination(id, page));
    RepresentationHeaders.describe(
        response, locale, Credentials.PRIVATE_POLICY, feed.self(), feed.pageType());
    response.addHeader(
        HttpHeaders.LINK, RepresentationHeaders.alternate(feed.self(), feed.apiType()));
    if (request.checkNotModified(
        validators.weak(0, feed, MediaType.APPLICATION_ATOM_XML, locale))) {
      return null;
    }
    response.setContentType(AtomFeeds.CONTENT_TYPE);
    return new ModelAndView("search/notifications-feed", Map.of("feed", feed));
  }

  /** A collection carries no version of its own: its tag holds 0. Only the owner reads it. */
  @GetMapping(produces = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
  ResponseEntity<CollectionModel<EntityModel<NotificationView>>> list(
      @PathVariable UUID id,
      @RequestParam(required = false) String after,
      @RequestParam(required = false) String before,
      @AuthenticationPrincipal CurrentUser user,
      Locale locale,
      NativeWebRequest request,
      HttpServletResponse response)
      throws HttpMediaTypeNotAcceptableException {
    MediaType selected =
        representations.selectBeside(
            request, false, List.of(MediaType.TEXT_HTML, MediaType.APPLICATION_ATOM_XML));
    NotificationCursor cursor = NotificationCursorToken.read(after, before);
    NotificationPage page =
        SearchRefusals.lookUp(() -> notifications.list(user, id, cursor, Pagination.PAGE_SIZE));
    List<EntityModel<NotificationView>> items =
        page.notifications().stream().map(found -> assembler.toModel(id, found)).toList();
    String self = SearchLinkBuilder.notificationsOf(id, cursor);
    NotificationsView view =
        new NotificationsView(
            self, pagination(id, page), items.stream().map(EntityModel::getContent).toList());
    RepresentationHeaders.describe(
        response, locale, Credentials.PRIVATE_POLICY, self, MediaType.TEXT_HTML_VALUE);
    if (request.checkNotModified(validators.strong(0, view, selected, locale))) {
      return null;
    }
    List<Link> links = new ArrayList<>(List.of(Link.of(self)));
    links.addAll(view.pagination().links());
    return ResponseEntity.ok().contentType(selected).body(CollectionModel.of(items, links));
  }

  private static Pagination pagination(UUID id, NotificationPage page) {
    List<String> prev =
        page.hasPrevious()
            ? List.of(
                SearchLinkBuilder.notificationsOf(
                    id, edge(page.notifications().getFirst(), BEFORE)))
            : List.of();
    List<String> next =
        page.hasNext()
            ? List.of(
                SearchLinkBuilder.notificationsOf(id, edge(page.notifications().getLast(), AFTER)))
            : List.of();
    return Pagination.of(prev, next);
  }

  /** The values come from the database, so the next query compares with the stored instant. */
  private static NotificationCursor edge(Notification notification, PageDirection direction) {
    return new NotificationCursor(
        notification.createdAt(), notification.listingId(), notification.searchId(), direction);
  }
}
