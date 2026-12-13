package fr.uca.dons.shared.web;

/** The characters that input text may hold. */
final class TextCharacters {

  private TextCharacters() {}

  static boolean isSingleLine(String text) {
    return text.codePoints()
        .noneMatch(codePoint -> isControl(codePoint) || isOutsideXml(codePoint));
  }

  static boolean isMultiLine(String text) {
    return text.codePoints()
        .noneMatch(codePoint ->
            (isControl(codePoint) && !isLineSpace(codePoint)) || isOutsideXml(codePoint));
  }

  /** The C0 controls, DEL and the C1 controls (Unicode general category Cc). */
  private static boolean isControl(int codePoint) {
    return codePoint < 0x20 || (codePoint >= 0x7F && codePoint <= 0x9F);
  }

  private static boolean isLineSpace(int codePoint) {
    return codePoint == '\t' || codePoint == '\n' || codePoint == '\r';
  }

  /** Outside the production Char of XML 1.0, section 2.2. */
  private static boolean isOutsideXml(int codePoint) {
    return (codePoint >= 0xD800 && codePoint <= 0xDFFF)
        || codePoint == 0xFFFE
        || codePoint == 0xFFFF;
  }
}
