package fr.uca.dons.listing.web;

import fr.uca.dons.listing.web.ListingFormView.Choice;
import java.util.List;

/**
 * {@code next}, {@code prev} and {@code createForm} are lists of one address or none, so that the
 * template shows a link with a section and no logic.
 */
record ListingSearchView(
    String self,
    String alternateType,
    String feedType,
    String action,
    String text,
    int textMaxLength,
    List<Choice> zones,
    List<Choice> conditions,
    List<Choice> deliveries,
    String keywords,
    List<ListingView> listings,
    List<String> next,
    List<String> prev,
    List<String> createForm) {

  ListingSearchView {
    zones = List.copyOf(zones);
    conditions = List.copyOf(conditions);
    deliveries = List.copyOf(deliveries);
    listings = List.copyOf(listings);
    next = List.copyOf(next);
    prev = List.copyOf(prev);
    createForm = List.copyOf(createForm);
  }
}
