package fr.uca.dons.listing.domain;

import java.util.Arrays;

/** The place of the object of a listing. The code is the INSEE number of the department. */
public enum Zone {
  ALLIER("03"),
  CANTAL("15"),
  HAUTE_LOIRE("43"),
  PUY_DE_DOME("63");

  private final String code;

  Zone(String code) {
    this.code = code;
  }

  public String code() {
    return code;
  }

  public static Zone fromCode(String code) {
    return Arrays.stream(values())
        .filter(zone -> zone.code.equals(code))
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException("Not a zone code"));
  }
}
