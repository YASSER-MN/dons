package fr.uca.dons.listing.domain;

import java.util.HashSet;
import java.util.List;
import java.util.regex.Pattern;

/** The keywords of a listing: 0 to 10 distinct slugs, in the order that the donor gave. */
public record Keywords(List<String> slugs) {

  public static final int MAX_COUNT = 10;

  /** One keyword: also the pattern of the path variable of a keyword. */
  public static final String SLUG_RULE = "[a-z0-9-]{1,30}";

  private static final Pattern SLUG = Pattern.compile(SLUG_RULE);

  public Keywords {
    slugs = List.copyOf(slugs);
    if (slugs.size() > MAX_COUNT
        || !slugs.stream().allMatch(slug -> SLUG.matcher(slug).matches())
        || new HashSet<>(slugs).size() != slugs.size()) {
      throw new IllegalArgumentException("Not a list of keywords");
    }
  }
}
