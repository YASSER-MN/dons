package fr.uca.dons.social.web;

import fr.uca.dons.listing.application.AvailableListing;
import java.util.List;
import java.util.UUID;

/** A checkbox of the create form or the edit form of a lot: a listing that the lot can take. */
record LotChoice(String id, String title, boolean checked) {

  static List<LotChoice> of(List<AvailableListing> available, List<UUID> checkedIds) {
    return available.stream()
        .map(listing ->
            new LotChoice(
                listing.id().toString(), listing.title(), checkedIds.contains(listing.id())))
        .toList();
  }
}
