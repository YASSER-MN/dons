package fr.uca.dons.social.web;

import fr.uca.dons.social.domain.LotItem;

/** A listing that the edit form of a lot can remove, given or not. */
record LotEditFormItem(String id, String title, boolean given) {

  static LotEditFormItem of(LotItem item) {
    return new LotEditFormItem(item.listingId().toString(), item.title(), item.given());
  }
}
