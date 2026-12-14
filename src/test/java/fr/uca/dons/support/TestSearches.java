package fr.uca.dons.support;

/** The saved searches of db/testdata. No test writes them. */
public final class TestSearches {

  /** A search of camille with a text, a zone and the keywords {@code velo} and {@code enfant}. */
  public static final String CAMILLE_SEARCH_ID = "5a7c9e1b-3d5f-4a2c-8e4b-6c8d0f2a4b01";

  /** A search of dominique with no filter and notify off. */
  public static final String DOMINIQUE_SEARCH_ID = "5a7c9e1b-3d5f-4a2c-8e4b-6c8d0f2a4b02";

  /** Two searches of camille, older than {@link #CAMILLE_SEARCH_ID}, that share their instant. */
  public static final String TIE_HIGHER_ID = "5a7c9e1b-3d5f-4a2c-8e4b-6c8d0f2a4b04";

  public static final String TIE_LOWER_ID = "5a7c9e1b-3d5f-4a2c-8e4b-6c8d0f2a4b03";

  private TestSearches() {}
}
