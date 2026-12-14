package fr.uca.dons.search.web;

import fr.uca.dons.search.domain.Filters;
import fr.uca.dons.search.domain.SavedSearch;
import fr.uca.dons.shared.web.ListingLinks;
import java.util.List;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.Link;
import org.springframework.stereotype.Component;

@Component
class SearchModelAssembler {

  private final ListingLinks listingLinks;

  SearchModelAssembler(ListingLinks listingLinks) {
    this.listingLinks = listingLinks;
  }

  EntityModel<SearchView> toModel(SavedSearch search) {
    Codes codes = Codes.of(search.filters());
    String self = SearchLinkBuilder.searchOf(search.ownerId(), search.id());
    return EntityModel.of(
        new SearchView(
            self,
            codes.text(),
            codes.zone(),
            codes.condition(),
            codes.delivery(),
            codes.keywords(),
            search.notifies(),
            search.createdAt()),
        Link.of(self));
  }

  SearchesPageView.Item toPageItem(SavedSearch search) {
    Codes codes = Codes.of(search.filters());
    return new SearchesPageView.Item(
        codes.text(),
        codes.zone(),
        codes.condition(),
        codes.delivery(),
        codes.keywords(),
        !codes.keywords().isEmpty(),
        listingLinks
            .toTheResults(
                codes.text(), codes.zone(), codes.condition(), codes.delivery(), codes.keywords())
            .getHref());
  }

  /** The filters as the codes that a listing search reads; null for an absent filter. */
  private record Codes(
      String text, String zone, String condition, String delivery, List<String> keywords) {

    static Codes of(Filters filters) {
      return new Codes(
          filters.text(),
          filters.zone() == null ? null : filters.zone().code(),
          filters.condition() == null ? null : filters.condition().code(),
          filters.delivery() == null ? null : filters.delivery().code(),
          filters.keywords().slugs());
    }
  }
}
