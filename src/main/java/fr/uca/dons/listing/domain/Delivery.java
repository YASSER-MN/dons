package fr.uca.dons.listing.domain;

import java.util.Arrays;

/** How the object reaches the taker: hand delivery only, or shipping possible (F-02). */
public enum Delivery {
  HAND("hand"),
  SHIPPING("shipping");

  private final String code;

  Delivery(String code) {
    this.code = code;
  }

  public String code() {
    return code;
  }

  public static Delivery fromCode(String code) {
    return Arrays.stream(values())
        .filter(delivery -> delivery.code.equals(code))
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException("Not a delivery code"));
  }
}
