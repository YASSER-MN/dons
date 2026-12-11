package fr.uca.dons.listing.domain;

import java.util.Arrays;

/** The state of the object of a listing. The code is the value of the API and of the forms. */
public enum Condition {
  NEW("new"),
  VERY_GOOD("very-good"),
  GOOD("good"),
  FAIR("fair"),
  FOR_PARTS("for-parts");

  private final String code;

  Condition(String code) {
    this.code = code;
  }

  public String code() {
    return code;
  }

  public static Condition fromCode(String code) {
    return Arrays.stream(values())
        .filter(condition -> condition.code.equals(code))
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException("Not a condition code"));
  }
}
