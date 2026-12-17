package fr.uca.dons.shared.web;

/** The form in which a text of several lines is counted and stored. */
public final class MultiLineTexts {

  private MultiLineTexts() {}

  /**
   * A browser submits each line break of a {@code textarea} as CRLF, but its {@code maxlength}
   * counts one character: the size rule must count the same.
   */
  public static String normalized(String text) {
    return text == null ? null : text.strip().replace("\r\n", "\n");
  }
}
