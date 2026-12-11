package fr.uca.dons.listing.persistence;

import fr.uca.dons.listing.domain.Condition;
import fr.uca.dons.listing.domain.Delivery;
import fr.uca.dons.listing.domain.Keywords;
import fr.uca.dons.listing.domain.Listing;
import fr.uca.dons.listing.domain.Zone;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.MappedCollection;
import org.springframework.data.relational.core.mapping.Table;

// Each column is named: a derived name is quoted in upper case by the H2 dialect, and the schema
// holds lower-case names on H2 and on PostgreSQL. The codes are stored, not the enum names.
@Table("listings")
record ListingRow(
    @Id @Column("id") UUID id,
    @Column("donor_id") UUID donorId,
    @Column("title") String title,
    @Column("description") String description,
    @Column("item_condition") String condition,
    @Column("zone") String zone,
    @Column("delivery") String delivery,
    @MappedCollection(idColumn = "listing_id", keyColumn = "position") List<KeywordRow> keywords,
    @Column("published_at") Instant publishedAt,
    @Column("updated_at") Instant updatedAt,
    @Column("given") boolean given,
    @Column("deleted_at") Instant deletedAt,
    @Version @Column("version") Long version) {

  static ListingRow of(Listing listing) {
    return new ListingRow(
        listing.id(),
        listing.donorId(),
        listing.title(),
        listing.description(),
        listing.condition().code(),
        listing.zone().code(),
        listing.delivery().code(),
        listing.keywords().slugs().stream().map(KeywordRow::new).toList(),
        listing.publishedAt(),
        listing.updatedAt(),
        listing.given(),
        listing.deletedAt(),
        listing.version());
  }

  Listing toListing() {
    return new Listing(
        id,
        donorId,
        title,
        description,
        Condition.fromCode(condition),
        Zone.fromCode(zone),
        Delivery.fromCode(delivery),
        new Keywords(keywords.stream().map(KeywordRow::keyword).toList()),
        publishedAt,
        updatedAt,
        given,
        deletedAt,
        version);
  }
}
