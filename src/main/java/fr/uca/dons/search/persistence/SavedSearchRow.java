package fr.uca.dons.search.persistence;

import fr.uca.dons.listing.domain.Condition;
import fr.uca.dons.listing.domain.Delivery;
import fr.uca.dons.listing.domain.Keywords;
import fr.uca.dons.listing.domain.Zone;
import fr.uca.dons.search.domain.Filters;
import fr.uca.dons.search.domain.SavedSearch;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.MappedCollection;
import org.springframework.data.relational.core.mapping.Table;

// Each column is named, as in ListingRow: the H2 dialect quotes a derived name in upper case.
@Table("saved_searches")
record SavedSearchRow(
    @Id @Column("id") UUID id,
    @Column("owner_id") UUID ownerId,
    @Column("text") String text,
    @Column("zone") String zone,
    @Column("item_condition") String condition,
    @Column("delivery") String delivery,
    @MappedCollection(idColumn = "search_id", keyColumn = "position")
        List<SearchKeywordRow> keywords,
    @Column("notify") boolean notifies,
    @Column("created_at") Instant createdAt,
    @Version @Column("version") Long version) {

  static SavedSearchRow of(SavedSearch search) {
    Filters filters = search.filters();
    return new SavedSearchRow(
        search.id(),
        search.ownerId(),
        filters.text(),
        filters.zone() == null ? null : filters.zone().code(),
        filters.condition() == null ? null : filters.condition().code(),
        filters.delivery() == null ? null : filters.delivery().code(),
        filters.keywords().slugs().stream().map(SearchKeywordRow::new).toList(),
        search.notifies(),
        search.createdAt(),
        search.version());
  }

  SavedSearch toSavedSearch() {
    return new SavedSearch(
        id,
        ownerId,
        new Filters(
            text,
            zone == null ? null : Zone.fromCode(zone),
            condition == null ? null : Condition.fromCode(condition),
            delivery == null ? null : Delivery.fromCode(delivery),
            new Keywords(keywords.stream().map(SearchKeywordRow::keyword).toList())),
        notifies,
        createdAt,
        version);
  }
}
