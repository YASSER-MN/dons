package fr.uca.dons.shared;

/** The place of a row in a list that a column of instants and the column id order. */
public final class InstantKeyset {

  private InstantKeyset() {}

  /**
   * It compares with the parameters instant and id, which hold the values of the cursor, so a
   * deleted edge row is still a position. The column is a name from the code, never an input.
   */
  public static String predicate(String column, String comparison) {
    return "("
        + column
        + " "
        + comparison
        + " :instant or ("
        + column
        + " = :instant and id "
        + comparison
        + " :id))";
  }
}
