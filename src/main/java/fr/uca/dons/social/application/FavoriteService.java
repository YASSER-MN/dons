package fr.uca.dons.social.application;

import fr.uca.dons.shared.CurrentUser;
import fr.uca.dons.social.domain.Favorite;
import fr.uca.dons.social.domain.FavoriteChoice;
import fr.uca.dons.social.domain.ListedFavorite;
import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FavoriteService {

  /** The favourite after a PUT, and whether this request stored it. */
  public record Added(Favorite favorite, boolean created) {}

  private final FavoriteRepository favorites;
  private final Clock clock;

  FavoriteService(FavoriteRepository favorites, Clock clock) {
    this.favorites = favorites;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public Favorite find(CurrentUser user, UUID ownerId, UUID listingId) {
    requireOwner(user, ownerId);
    return favorites.find(ownerId, listingId).orElseThrow(FavoriteNotFound::new);
  }

  @Transactional(readOnly = true)
  public FavoriteChoice choice(CurrentUser user, UUID ownerId, UUID listingId) {
    requireOwner(user, ownerId);
    return favorites.choice(ownerId, listingId).orElseThrow(FavoriteNotFound::new);
  }

  /** A user asks only about their own favourites, so no owner check applies. */
  @Transactional(readOnly = true)
  public boolean isFavorite(UUID userId, UUID listingId) {
    return favorites.find(userId, listingId).isPresent();
  }

  @Transactional(readOnly = true)
  public List<ListedFavorite> list(CurrentUser user, UUID ownerId) {
    requireOwner(user, ownerId);
    return favorites.list(ownerId);
  }

  @Transactional
  public void remove(CurrentUser user, UUID ownerId, UUID listingId) {
    requireOwner(user, ownerId);
    favorites.remove(ownerId, listingId);
  }

  /**
   * No transaction spans the insert and the read: an error puts a PostgreSQL transaction in aborted
   * state, so the read that follows a refused insert of a race could not run in it.
   */
  public Added add(CurrentUser user, UUID ownerId, UUID listingId) {
    requireOwner(user, ownerId);
    Favorite favorite = new Favorite(ownerId, listingId, clock.instant());
    if (favorites.add(favorite)) {
      return new Added(favorite, true);
    }
    return favorites
        .find(ownerId, listingId)
        .map(existing -> new Added(existing, false))
        .orElseThrow(FavoriteNotFound::new);
  }

  /** Only the owner reaches a favourite; another user sees none, not even that it exists. */
  private static void requireOwner(CurrentUser user, UUID ownerId) {
    if (!ownerId.equals(user.id())) {
      throw new FavoriteNotFound();
    }
  }
}
