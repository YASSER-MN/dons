package fr.uca.dons.listing.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import fr.uca.dons.support.Req;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class DeliveryTest {

  private static final List<String> CODES = List.of("hand", "shipping");

  @Test
  @Req("F-02")
  void mapsEachCodeOfTheListToOneDelivery() {
    assertThat(CODES)
        .map(Delivery::fromCode)
        .doesNotHaveDuplicates()
        .map(Delivery::code)
        .containsExactlyElementsOf(CODES);
    assertThat(Delivery.values()).hasSize(CODES.size());
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "Hand", "post", "hand-delivery", "shipping "})
  @Req("F-02")
  void refusesACodeOutsideTheList(String code) {
    assertThatThrownBy(() -> Delivery.fromCode(code)).isInstanceOf(IllegalArgumentException.class);
  }
}
