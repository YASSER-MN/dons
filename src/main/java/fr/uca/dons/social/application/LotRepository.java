package fr.uca.dons.social.application;

import fr.uca.dons.social.domain.Lot;
import java.util.Optional;
import java.util.UUID;

public interface LotRepository {

  /** The lot with its items in the order in which they were added, without the deleted listings. */
  Optional<Lot> find(UUID lotId);

  /** A page of the lots that the user created or is the donor of. No cursor: the first page. */
  LotPage list(UUID userId, LotCursor cursor, int size);

  /** Stores the lot and its items, each added at the instant of the lot. */
  void add(Lot lot);
}
