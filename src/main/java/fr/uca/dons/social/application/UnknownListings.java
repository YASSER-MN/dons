package fr.uca.dons.social.application;

import java.util.List;

/** Entries of the chosen listings that name no listing, or a deleted one, by position from 0. */
public final class UnknownListings extends RuntimeException {

  private final List<Integer> positions;

  UnknownListings(List<Integer> positions) {
    this.positions = List.copyOf(positions);
  }

  public List<Integer> positions() {
    return positions;
  }
}
