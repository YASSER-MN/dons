package fr.uca.dons.listing.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import fr.uca.dons.listing.domain.ListingDeleted;
import fr.uca.dons.listing.domain.ListingGiven;
import fr.uca.dons.listing.domain.ListingNotFound;
import fr.uca.dons.listing.domain.ListingRefusal;
import fr.uca.dons.listing.domain.NotTheDonor;
import fr.uca.dons.support.Req;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class ListingRefusalsTest {

  static Stream<Arguments> refusalsAndStatuses() {
    return Stream.of(
        arguments(new ListingNotFound(), 404),
        arguments(new ListingDeleted(), 410),
        arguments(new NotTheDonor(), 403),
        arguments(new ListingGiven(), 409));
  }

  @ParameterizedTest
  @MethodSource("refusalsAndStatuses")
  @Req({"H-11", "S-05", "F-13"})
  void mapsEachRefusalToItsStatus(ListingRefusal refusal, int status) {
    assertThat(ListingRefusals.toResponse(refusal).getStatusCode().value()).isEqualTo(status);
  }
}
