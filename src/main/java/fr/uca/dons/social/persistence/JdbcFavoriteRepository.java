package fr.uca.dons.social.persistence;

import fr.uca.dons.social.application.FavoriteRepository;
import fr.uca.dons.social.domain.Favorite;
import fr.uca.dons.social.domain.FavoriteChoice;
import fr.uca.dons.social.domain.ListedFavorite;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcFavoriteRepository implements FavoriteRepository {

  private final JdbcClient jdbc;

  JdbcFavoriteRepository(JdbcClient jdbc) {
    this.jdbc = jdbc;
  }

  /**
   * Two requests can both pass the NOT EXISTS check; the primary key then refuses the second
   * insert, which counts as a pair already stored.
   */
  @Override
  public boolean add(Favorite favorite) {
    try {
      return jdbc.sql(
                  """
                  insert into favorites (user_id, listing_id, added_at)
                  select :userId, id, :addedAt from listings
                  where id = :listingId and deleted_at is null
                    and not exists (
                      select 1 from favorites
                      where user_id = :userId and listing_id = :listingId)
                  """)
              .param("userId", favorite.userId())
              .param("listingId", favorite.listingId())
              .param("addedAt", favorite.addedAt().atOffset(ZoneOffset.UTC))
              .update()
          == 1;
    } catch (DuplicateKeyException alreadyStored) {
      return false;
    }
  }

  @Override
  public Optional<Favorite> find(UUID userId, UUID listingId) {
    return jdbc.sql(
            """
            select favorites.added_at from favorites
            join listings on listings.id = favorites.listing_id
            where favorites.user_id = :userId and favorites.listing_id = :listingId
              and listings.deleted_at is null
            """)
        .param("userId", userId)
        .param("listingId", listingId)
        .query((result, row) ->
            new Favorite(
                userId, listingId, result.getObject("added_at", OffsetDateTime.class).toInstant()))
        .optional();
  }

  @Override
  public Optional<FavoriteChoice> choice(UUID userId, UUID listingId) {
    return jdbc.sql(
            """
            select listings.title, favorites.added_at from listings
            left join favorites
              on favorites.listing_id = listings.id and favorites.user_id = :userId
            where listings.id = :listingId and listings.deleted_at is null
            """)
        .param("userId", userId)
        .param("listingId", listingId)
        .query((result, row) ->
            new FavoriteChoice(result.getString("title"), result.getObject("added_at") != null))
        .optional();
  }

  @Override
  public void remove(UUID userId, UUID listingId) {
    jdbc.sql("delete from favorites where user_id = :userId and listing_id = :listingId")
        .param("userId", userId)
        .param("listingId", listingId)
        .update();
  }

  /** The listing id breaks a tie of two instants, so the order is the same at each read. */
  @Override
  public List<ListedFavorite> list(UUID userId) {
    return jdbc.sql(
            """
            select favorites.listing_id, favorites.added_at, listings.title from favorites
            join listings on listings.id = favorites.listing_id
            where favorites.user_id = :userId and listings.deleted_at is null
            order by favorites.added_at desc, favorites.listing_id desc
            """)
        .param("userId", userId)
        .query((result, row) ->
            new ListedFavorite(
                new Favorite(
                    userId,
                    result.getObject("listing_id", UUID.class),
                    result.getObject("added_at", OffsetDateTime.class).toInstant()),
                result.getString("title")))
        .list();
  }
}
