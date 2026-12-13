package fr.uca.dons.listing.application;

import java.util.List;

/** The keywords of one page, in alphabetical order, and whether a page exists on each side. */
public record KeywordPage(List<String> keywords, boolean hasNext, boolean hasPrevious) {

  public KeywordPage {
    keywords = List.copyOf(keywords);
  }
}
