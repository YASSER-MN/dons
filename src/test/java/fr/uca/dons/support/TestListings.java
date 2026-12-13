package fr.uca.dons.support;

import java.util.List;
import org.springframework.web.util.UriComponentsBuilder;

/** The listings of db/testdata. */
public final class TestListings {

  /** A listing of camille that no test writes. */
  public static final String BICYCLE_ID = "6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f01";

  /** A given listing of camille: an edit of it answers 409. */
  public static final String LAMP_ID = "6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f02";

  /** A listing of dominique with markup in its title and its description, that no test writes. */
  public static final String MARKUP_ID = "6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f03";

  /** A deleted listing of camille: its row stays as a tombstone, so a read answers 410. */
  public static final String DELETED_ID = "6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f04";

  /**
   * A listing of camille that the edit tests share: each test reads its current tag first and
   * checks only its own change.
   */
  public static final String EDITED_ID = "6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f05";

  /**
   * A listing of camille that only the test of marking it given writes: a given listing is final.
   */
  public static final String TO_GIVE_ID = "6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f06";

  /** A listing of camille that only the test of its deletion writes. */
  public static final String TO_DELETE_ID = "6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f07";

  /** A given listing of camille that only the test of its deletion writes. */
  public static final String GIVEN_TO_DELETE_ID = "6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f08";

  /**
   * A listing of camille that only the tests of refused writes use. The test of a stale tag edits
   * it with its own values, so its representation stays the same.
   */
  public static final String GUARDED_ID = "6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f09";

  /**
   * A listing of camille that only the form test of marking it given writes: a given listing is
   * final.
   */
  public static final String FORM_TO_GIVE_ID = "6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f0b";

  /** A listing of camille that only the form test of its deletion writes. */
  public static final String FORM_TO_DELETE_ID = "6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f0c";

  /** A listing of camille that only the form test of its deletion under a context path writes. */
  public static final String FORM_TO_DELETE_UNDER_CONTEXT_PATH_ID =
      "6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f0d";

  /**
   * A listing of camille that only the form tests of a concurrent write use: another write of it
   * commits between the read of a request and its save.
   */
  public static final String RACED_ID = "6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f0e";

  /**
   * A listing of camille that only the test of the HAL-FORMS answer to a PUT that marks it given
   * writes: a given listing is final.
   */
  public static final String HAL_FORMS_TO_GIVE_BY_PUT_ID = "6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f0f";

  /**
   * A listing of camille that only the test of the HAL-FORMS answer to a PATCH that marks it given
   * writes: a given listing is final.
   */
  public static final String HAL_FORMS_TO_GIVE_BY_PATCH_ID = "6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f10";

  /**
   * A listing of dominique published at the same instant as {@link #TIE_HIGHER_ID}, with the lower
   * id, that no test writes.
   */
  public static final String TIE_LOWER_ID = "6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f11";

  /**
   * A listing of dominique published at the same instant as {@link #TIE_LOWER_ID}, with the higher
   * id, that no test writes.
   */
  public static final String TIE_HIGHER_ID = "6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f12";

  /** A listing of dominique with a percent sign in its title, that no test writes. */
  public static final String PERCENT_ID = "6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f13";

  /**
   * A listing of dominique with an underscore and a backslash in its description, that no test
   * writes.
   */
  public static final String UNDERSCORE_AND_BACKSLASH_ID = "6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f14";

  /**
   * The newest of the six oldest listings, all of camille, in zone 43, in good condition and handed
   * over, that no test writes.
   */
  public static final String OLD_NEWEST_ID = "6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f1a";

  /** The one just older than {@link #OLD_NEWEST_ID}, of the same filters, that no test writes. */
  public static final String OLD_SECOND_ID = "6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f19";

  /**
   * A listing of dominique written before the input rule on control characters, with U+0001 in its
   * title and U+001F in its description, that no test writes. The oldest listing.
   */
  public static final String CONTROL_CHARACTERS_ID = "6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2f1b";

  /**
   * The keywords of the listings that no test writes or deletes, in alphabetical order. A
   * publication test can add others.
   */
  public static final List<String> LASTING_KEYWORDS =
      List.of("cadre-acier", "jardin", "metal", "velo", "ville");

  /** A keyword that only {@link #DELETED_ID} carries. */
  public static final String DELETED_LISTING_KEYWORD = "pin";

  /** An id of the listing pattern that no row has. */
  public static final String NO_SUCH_ID = "6e1f3a9c-4d2b-4c7e-8a5f-3b9d0c1e2fff";

  /**
   * The search with the three filters of the six oldest listings, from the absolute URL of the
   * collection, with its parameters in the order that the links of the server write them.
   */
  public static UriComponentsBuilder searchOfTheOldListings(String listingsUrl) {
    return UriComponentsBuilder.fromUriString(listingsUrl)
        .queryParam("zone", "43")
        .queryParam("condition", "good")
        .queryParam("delivery", "hand");
  }

  private TestListings() {}
}
