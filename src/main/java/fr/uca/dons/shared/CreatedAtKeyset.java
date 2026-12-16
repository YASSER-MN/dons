package fr.uca.dons.shared;

/** The place of a row in a list that the columns created_at and id order. */
public final class CreatedAtKeyset {

  private CreatedAtKeyset() {}

  /**
   * It compares with the parameters createdAt and id, which hold the values of the cursor, so a
   * deleted edge row is still a position.
   */
  public static String predicate(String comparison) {
    return "(created_at "
        + comparison
        + " :createdAt or (created_at = :createdAt and id "
        + comparison
        + " :id))";
  }
}
