package fr.uca.dons.listing.persistence;

import fr.uca.dons.listing.application.AvailableListing;
import fr.uca.dons.listing.application.ListingRepository;
import fr.uca.dons.listing.domain.Listing;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcListingRepository implements ListingRepository {

  private final JdbcAggregateOperations aggregates;
  private final JdbcClient jdbc;

  JdbcListingRepository(JdbcAggregateOperations aggregates, JdbcClient jdbc) {
    this.aggregates = aggregates;
    this.jdbc = jdbc;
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

  @Override
  public List<AvailableListing> findAvailable(UUID donorId, int limit) {
    return jdbc.sql(
            """
            select id, title from listings
            where donor_id = :donorId and given = false and deleted_at is null
            order by published_at desc, id desc
            limit :limit
            """)
        .param("donorId", donorId)
        .param("limit", limit)
        .query((result, rowNumber) ->
            new AvailableListing(result.getObject("id", UUID.class), result.getString("title")))
        .list();
  }
}
