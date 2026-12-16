package fr.uca.dons.support;

/**
 * The lots of db/testdata, which no test writes, and the listings of the lots that tests create.
 */
public final class TestLots {

  /**
   * An offer of camille: {@link TestListings#OLD_SECOND_ID} and {@link TestListings#OLD_NEWEST_ID},
   * added at the same instant.
   */
  public static final String CAMILLE_OFFER_ID = "9c3e5a7b-2d4f-4b6a-8c1e-5f7a9b1d3c01";

  /**
   * A request of dominique to camille, newer than every other lot: {@link
   * TestListings#OLD_NEWEST_ID}, then the given {@link TestListings#LAMP_ID}, then {@link
   * TestListings#DELETED_ID}.
   */
  public static final String DOMINIQUE_REQUEST_ID = "9c3e5a7b-2d4f-4b6a-8c1e-5f7a9b1d3c02";

  /**
   * An offer of dominique, {@link TestListings#MARKUP_ID}, of the instant of {@link
   * #TIE_HIGHER_ID}.
   */
  public static final String TIE_LOWER_ID = "9c3e5a7b-2d4f-4b6a-8c1e-5f7a9b1d3c03";

  /**
   * An offer of dominique, {@link TestListings#PERCENT_ID}, of the instant of {@link
   * #TIE_LOWER_ID}.
   */
  public static final String TIE_HIGHER_ID = "9c3e5a7b-2d4f-4b6a-8c1e-5f7a9b1d3c04";

  private TestLots() {}

  /** The JSON body of a listing for a lot of a test. It notifies no user of db/testdata. */
  public static String listingTitled(String title) {
    return """
    {"title": "%s",
     "description": "Un lot de vaisselle.",
     "condition": "good",
     "zone": "03",
     "delivery": "hand",
     "keywords": []}
    """
        .formatted(title);
  }
}
