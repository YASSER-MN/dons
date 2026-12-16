package fr.uca.dons.social.application;

import fr.uca.dons.social.domain.Lot;
import java.util.List;

/** One page of lots, newest first, and whether lots follow and precede it. */
public record LotPage(List<Lot> lots, boolean hasNext, boolean hasPrevious) {

  public LotPage {
    lots = List.copyOf(lots);
  }
}
