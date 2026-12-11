package fr.uca.dons.listing.persistence;

import fr.uca.dons.listing.application.ListingRepository;
import fr.uca.dons.listing.domain.Listing;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.stereotype.Repository;

@Repository
class JdbcListingRepository implements ListingRepository {

  private final JdbcAggregateOperations aggregates;

  JdbcListingRepository(JdbcAggregateOperations aggregates) {
    this.aggregates = aggregates;
  }

  @Override
  public Listing save(Listing listing) {
    return aggregates.save(ListingRow.of(listing)).toListing();
  }

  @Override
  public Optional<Listing> findById(UUID id) {
    return Optional.ofNullable(aggregates.findById(id, ListingRow.class))
        .map(ListingRow::toListing);
  }
}
