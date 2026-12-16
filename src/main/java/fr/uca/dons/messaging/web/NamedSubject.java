package fr.uca.dons.messaging.web;

import fr.uca.dons.messaging.domain.Subject;
import java.util.UUID;

/** The subject as a request names it: the id of a listing or the id of a lot, the other null. */
record NamedSubject(UUID listing, UUID lot) {

  boolean isNone() {
    return listing == null && lot == null;
  }

  boolean isOne() {
    return (listing == null) != (lot == null);
  }

  Subject toSubject() {
    return listing == null ? new Subject.OfLot(lot) : new Subject.OfListing(listing);
  }
}
