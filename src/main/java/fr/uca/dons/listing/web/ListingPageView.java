package fr.uca.dons.listing.web;

import java.util.List;

/**
 * The HTML page of a listing: the listing that the other representations show, and what only the
 * page has. {@code loginToContact} is a list of one address or none, so that the template shows the
 * link with a section and no logic.
 */
record ListingPageView(ListingView listing, List<String> loginToContact) {

  ListingPageView {
    loginToContact = List.copyOf(loginToContact);
  }

  boolean hasActions() {
    return listing.canEdit()
        || !loginToContact.isEmpty()
        || !listing.conversationForm().isEmpty()
        || !listing.favoriteForm().isEmpty()
        || !listing.lotCreateForm().isEmpty();
  }
}
