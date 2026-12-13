package fr.uca.dons.support;

/**
 * The favourites of camille in db/testdata, which no test writes. Camille also keeps {@link
 * TestListings#DELETED_ID}, the newest of the three, so a list shows that a deleted listing is left
 * out.
 */
public final class TestFavorites {

  /** The newer favourite of camille: the listing {@link TestListings#PERCENT_ID}. */
  public static final String NEWER_ADDED_AT = "2026-04-02T08:00:00Z";

  /**
   * The older favourite of camille: the listing {@link TestListings#UNDERSCORE_AND_BACKSLASH_ID}.
   */
  public static final String OLDER_ADDED_AT = "2026-04-01T08:00:00Z";

  private TestFavorites() {}
}
