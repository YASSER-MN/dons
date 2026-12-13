package fr.uca.dons.listing.web;

import fr.uca.dons.listing.web.ListingFormView.Choice;
import fr.uca.dons.shared.web.Pagination;
import java.util.List;

/**
 * {@code createForm} is a list of one address or none, so that the template shows a link with a
 * section and no logic.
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
    Pagination pagination,
    List<String> createForm) {

  ListingSearchView {
    zones = List.copyOf(zones);
    conditions = List.copyOf(conditions);
    deliveries = List.copyOf(deliveries);
    listings = List.copyOf(listings);
    createForm = List.copyOf(createForm);
  }
}
