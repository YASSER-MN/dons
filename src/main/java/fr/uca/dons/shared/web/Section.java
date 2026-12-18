package fr.uca.dons.shared.web;

/** The sections of the site, as the header of each page names them. */
public enum Section {
  LISTINGS("rel.listings.title"),
  FAVORITES("rel.favorites.title"),
  SEARCHES("rel.searches.title"),
  NOTIFICATIONS("rel.notifications.title"),
  LOTS("rel.lots.title"),
  CONVERSATIONS("rel.conversations.title"),
  PROFILE("root.profile");

  private final String titleKey;

  Section(String titleKey) {
    this.titleKey = titleKey;
  }

  String titleKey() {
    return titleKey;
  }
}
