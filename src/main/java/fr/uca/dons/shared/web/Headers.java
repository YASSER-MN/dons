package fr.uca.dons.shared.web;

import fr.uca.dons.shared.CurrentUser;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerMapping;

/** Builds the header of a page for its reader. */
@Component
class Headers {

  private final ListingLinks listings;
  private final FavoriteLinks favorites;
  private final SearchLinks searches;
  private final LotLinks lots;
  private final ConversationLinks conversations;
  private final AccountLinks accounts;

  Headers(
      ListingLinks listings,
      FavoriteLinks favorites,
      SearchLinks searches,
      LotLinks lots,
      ConversationLinks conversations,
      AccountLinks accounts) {
    this.listings = listings;
    this.favorites = favorites;
    this.searches = searches;
    this.lots = lots;
    this.conversations = conversations;
    this.accounts = accounts;
  }

  /** The header of a page that a controller answers, with the current section marked. */
  HeaderView of(HttpServletRequest request, CurrentUser reader) {
    HeaderView header = withoutCurrentItem(reader);
    return new HeaderView(
        header.root(), header.items().stream().map(item -> marked(item, request)).toList());
  }

  HeaderView withoutCurrentItem(CurrentUser reader) {
    return new HeaderView(
        RootController.url().toString(), reader == null ? itemsOfAVisitor() : itemsOf(reader.id()));
  }

  private List<HeaderView.Item> itemsOfAVisitor() {
    return List.of(
        item(Section.LISTINGS.titleKey(), listings.toTheListings().getHref()),
        item("root.login", accounts.ofTheLoginPage().toString()),
        item("root.register", accounts.ofTheRegistrationForm().toString()));
  }

  private List<HeaderView.Item> itemsOf(UUID userId) {
    return List.of(
        item(Section.LISTINGS.titleKey(), listings.toTheListings().getHref()),
        item(Section.FAVORITES.titleKey(), favorites.toTheFavorites(userId).getHref()),
        item(Section.SEARCHES.titleKey(), searches.toTheSearches(userId).getHref()),
        item(Section.NOTIFICATIONS.titleKey(), searches.toTheNotifications(userId).getHref()),
        item(Section.LOTS.titleKey(), lots.toTheLots(userId).getHref()),
        item(Section.CONVERSATIONS.titleKey(), conversations.toTheConversations(userId).getHref()),
        item(Section.PROFILE.titleKey(), accounts.ofTheProfile(userId).toString()));
  }

  private static HeaderView.Item item(String name, String href) {
    return new HeaderView.Item(name, href, List.of());
  }

  /** WAI-ARIA 1.2: "page" is the page itself, "true" is the current item of a set of links. */
  private static HeaderView.Item marked(HeaderView.Item item, HttpServletRequest request) {
    if (URI.create(item.href()).getRawPath().equals(request.getRequestURI())) {
      return new HeaderView.Item(item.name(), item.href(), List.of("page"));
    }
    if (isAbove(request, item)) {
      return new HeaderView.Item(item.name(), item.href(), List.of("true"));
    }
    return item;
  }

  private static boolean isAbove(HttpServletRequest request, HeaderView.Item item) {
    if (request.getAttribute(HandlerMapping.BEST_MATCHING_HANDLER_ATTRIBUTE)
        instanceof HandlerMethod handler) {
      BelowSection below = handler.getBeanType().getAnnotation(BelowSection.class);
      return below != null && below.value().titleKey().equals(item.name());
    }
    return false;
  }
}
