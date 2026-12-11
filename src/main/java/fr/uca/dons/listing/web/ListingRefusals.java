package fr.uca.dons.listing.web;

import fr.uca.dons.listing.domain.Listing;
import fr.uca.dons.listing.domain.ListingDeleted;
import fr.uca.dons.listing.domain.ListingGiven;
import fr.uca.dons.listing.domain.ListingNotFound;
import fr.uca.dons.listing.domain.ListingRefusal;
import fr.uca.dons.listing.domain.NotTheDonor;
import java.util.function.Supplier;
import org.springframework.http.HttpStatus;
import org.springframework.web.ErrorResponseException;

final class ListingRefusals {

  private ListingRefusals() {}

  static Listing lookUp(Supplier<Listing> lookup) {
    try {
      return lookup.get();
    } catch (ListingRefusal refusal) {
      throw toResponse(refusal);
    }
  }

  static ErrorResponseException toResponse(ListingRefusal refusal) {
    HttpStatus status =
        switch (refusal) {
          case ListingNotFound notFound -> HttpStatus.NOT_FOUND;
          case ListingDeleted deleted -> HttpStatus.GONE;
          case NotTheDonor notTheDonor -> HttpStatus.FORBIDDEN;
          case ListingGiven given -> HttpStatus.CONFLICT;
        };
    return new ErrorResponseException(status);
  }
}
