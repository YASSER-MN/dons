package fr.uca.dons.identity.domain;

import java.util.regex.Pattern;

// The name that a person logs in with. No representation of a user shows it.
public record Username(String value) {

  public static final int MAX_LENGTH = 30;

  public static final String RULE = "[a-z0-9_-]{3," + MAX_LENGTH + "}";

  private static final Pattern VALID = Pattern.compile(RULE);

  public Username {
    if (!VALID.matcher(value).matches()) {
      throw new IllegalArgumentException("Not a username");
    }
  }
}
