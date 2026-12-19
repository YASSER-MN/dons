package fr.uca.dons.search.web;

import fr.uca.dons.listing.application.SearchCriteria;
import fr.uca.dons.listing.domain.Condition;
import fr.uca.dons.listing.domain.Delivery;
import fr.uca.dons.listing.domain.Zone;
import fr.uca.dons.search.domain.Filters;
import fr.uca.dons.search.domain.SavedSearch;
import fr.uca.dons.shared.web.Choice;
import fr.uca.dons.shared.web.FormActions;
import fr.uca.dons.shared.web.InputRecordMetadata;
import fr.uca.dons.shared.web.ListingLinks;
import fr.uca.dons.shared.web.MergePatch;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.LinkRelation;
import org.springframework.hateoas.mediatype.Affordances;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

@Component
class SearchModelAssembler {

  private static final LinkRelation RESULTS = LinkRelation.of("results");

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
        Affordances.of(Link.of(self))
            .afford(HttpMethod.PATCH)
            .withInput(InputRecordMetadata.of(SearchChange.class))
            .withInputMediaType(MediaType.parseMediaType(MergePatch.MEDIA_TYPE))
            .andAfford(HttpMethod.DELETE)
            .withName("delete")
            .toLink(),
        Link.of(SearchLinkBuilder.searchesOf(search.ownerId(), null), IanaLinkRelations.COLLECTION),
        toTheResultsOf(codes).withRel(RESULTS));
  }

  SearchesPageView.Item toPageItem(SavedSearch search) {
    Codes codes = Codes.of(search.filters());
    return new SearchesPageView.Item(
        SearchLinkBuilder.searchOf(search.ownerId(), search.id()),
        codes.text(),
        codes.zone(),
        codes.condition(),
        codes.delivery(),
        codes.keywords(),
        !codes.keywords().isEmpty(),
        toTheResultsOf(codes).getHref());
  }

  private Link toTheResultsOf(Codes codes) {
    return listingLinks.toTheResults(
        codes.text(), codes.zone(), codes.condition(), codes.delivery(), codes.keywords());
  }

  /**
   * The create form of a saved search with these values in its fields. A field that the request
   * left out shows empty: the template engine refuses to print null.
   */
  SearchFormView toCreateForm(UUID ownerId, SearchFormInput values, List<String> errors) {
    return new SearchFormView(
        SearchLinkBuilder.createFormOf(ownerId),
        SearchLinkBuilder.searchesOf(ownerId, null),
        Objects.requireNonNullElse(values.text(), ""),
        SearchCriteria.TEXT_MAX_LENGTH,
        Choice.of(Arrays.stream(Zone.values()).map(Zone::code), values.zone()),
        Choice.of(Arrays.stream(Condition.values()).map(Condition::code), values.condition()),
        Choice.of(Arrays.stream(Delivery.values()).map(Delivery::code), values.delivery()),
        Objects.requireNonNullElse(values.keywords(), ""),
        Boolean.TRUE.equals(values.notifies()),
        !errors.isEmpty(),
        errors);
  }

  /**
   * The edit form of a saved search: the box shows this state, and the version is always the
   * current one, so that a form shown again after a conflict can be sent again.
   */
  SearchEditFormView toEditForm(SavedSearch search, boolean notifies, List<String> errors) {
    return new SearchEditFormView(
        SearchLinkBuilder.editFormOf(search.ownerId(), search.id()),
        SearchLinkBuilder.searchOf(search.ownerId(), search.id()),
        FormActions.DELETE,
        search.version(),
        toPageItem(search),
        notifies,
        !errors.isEmpty(),
        errors);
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
