package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Stylesheet;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/** The rules of the stylesheet that a browser does not report: contrast, tokens, constructs. */
class StylesheetTest {

  private static final String TOKENS = "@layer tokens > :root";
  private static final String DARK_TOKENS =
      "@layer tokens > @media (prefers-color-scheme: dark) > :root";
  private static final String FORCED_COLORS = "@media (forced-colors: active)";

  private static final List<Pair> TEXT_PAIRS =
      List.of(
          new Pair("text", "bg"),
          new Pair("text", "surface"),
          new Pair("text", "sunken"),
          new Pair("muted", "bg"),
          new Pair("muted", "surface"),
          new Pair("muted", "sunken"),
          new Pair("accent", "bg"),
          new Pair("accent", "surface"),
          new Pair("accent", "sunken"),
          new Pair("error", "bg"),
          new Pair("error", "surface"),
          new Pair("error", "error-soft"),
          new Pair("on-accent", "accent"),
          new Pair("on-accent", "accent-strong"));

  /**
   * The focus outline has the accent colour, and the button that deletes has a border of the error
   * colour. The token {@code --line} has no pair: it is decorative, and no information depends on
   * it (WCAG 2.2, criterion 1.4.11).
   */
  private static final List<Pair> BORDER_AND_FOCUS_PAIRS =
      List.of(
          new Pair("border", "bg"),
          new Pair("border", "surface"),
          new Pair("border", "sunken"),
          new Pair("accent", "bg"),
          new Pair("accent", "surface"),
          new Pair("accent", "sunken"),
          new Pair("error", "bg"));

  private static final Pattern COLOUR_PROPERTY =
      Pattern.compile(
          "--.*|(.*-)?(color|shadow)|background.*|border.*|outline.*|text-decoration.*"
              + "|column-rule.*|fill|stroke");

  private static final Pattern WORD_WITHOUT_COLOUR =
      Pattern.compile(
          "[\\d.]+(rem|px|em|ch|%)?|solid|none|underline|transparent|currentColor|inherit");

  /** A list in a selector, with the role that follows it when there is one. */
  private static final Pattern LIST_ELEMENT =
      Pattern.compile("(?<![\\w.#-])(?:ol|ul|li)(?![\\w-])(\\[role=\"list\"\\])?");

  /** CSS Color Module Level 4, section 6.2. */
  private static final Set<String> SYSTEM_COLOURS =
      Set.of(
          "AccentColor",
          "AccentColorText",
          "ActiveText",
          "ButtonBorder",
          "ButtonFace",
          "ButtonText",
          "Canvas",
          "CanvasText",
          "Field",
          "FieldText",
          "GrayText",
          "Highlight",
          "HighlightText",
          "LinkText",
          "Mark",
          "MarkText",
          "SelectedItem",
          "SelectedItemText",
          "VisitedText");

  /** A whole word of the value, so that a size computed from a token does not match. */
  private static final Pattern SIZE_TOKEN =
      Pattern.compile("(?<!\\S)var\\(--size-[\\w-]+\\)(?![^\\s/])");

  /** A class, an id or a longer name that holds the word does not match. */
  private static final Pattern DATE_ELEMENT = Pattern.compile("(?<![\\w.#-])time(?![\\w-])");

  private String source;
  private String css;
  private List<Declaration> declarations;

  private enum Scheme {
    LIGHT,
    DARK
  }

  private record Pair(String foreground, String background) {}

  /** A declaration with the at-rules and the selector around it, outermost first. */
  private record Declaration(String context, String property, String value) {

    boolean isToken() {
      return context.equals(TOKENS) || context.equals(DARK_TOKENS);
    }
  }

  @BeforeEach
  void readsTheStylesheet() throws IOException {
    source = Files.readString(Stylesheet.FILE, StandardCharsets.UTF_8);
    css = source.replaceAll("(?s)/\\*.*?\\*/", "");
    declarations = parse(css);
  }

  @ParameterizedTest
  @EnumSource(Scheme.class)
  void everyTextPairReachesAContrastOf4Point5(Scheme scheme) {
    assertContrast(TEXT_PAIRS, scheme, 4.5);
  }

  @ParameterizedTest
  @EnumSource(Scheme.class)
  void borderAndFocusReachAContrastOf3(Scheme scheme) {
    assertContrast(BORDER_AND_FOCUS_PAIRS, scheme, 3);
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "@import",
        "@font-face",
        "url\\(",
        "!\\s*important",
        "(?<![\\w-])display\\s*:\\s*none",
        "(?<![\\w-])visibility\\s*:",
        "(?<![\\w-])content\\s*:",
        "(?<![\\w-])outline(-style|-width)?\\s*:\\s*(none|0)(?![\\w.])",
        "(?<![\\w-])font(-size)?\\s*:[^;}]*\\dpx"
      })
  void holdsNoForbiddenConstruct(String construct) {
    assertThat(withTokenValues(css))
        .doesNotContainPattern(Pattern.compile(construct, Pattern.CASE_INSENSITIVE));
  }

  /** Safari does not expose a list with no marker as a list, unless its role is written. */
  @Test
  void hidesListMarkersOnlyOnAListWithItsRole() {
    List<String> selectors =
        declarations.stream()
            .filter(declaration -> declaration.property().startsWith("list-style"))
            .filter(declaration -> declaration.value().contains("none"))
            .map(Declaration::context)
            .toList();

    assertThat(selectors)
        .anyMatch(selector -> selector.contains("ol[role=\"list\"]"))
        .allSatisfy(selector ->
            assertThat(LIST_ELEMENT.matcher(selector).results())
                .as(selector)
                .isNotEmpty()
                .allMatch(list -> "[role=\"list\"]".equals(list.group(1))));
  }

  @Test
  void usesNoColourOutsideTheTokens() {
    assertThat(declarations)
        .filteredOn(declaration -> !declaration.isToken())
        .filteredOn(declaration -> COLOUR_PROPERTY.matcher(declaration.property()).matches())
        .isNotEmpty()
        .allSatisfy(declaration -> assertThat(coloursTypedIn(declaration)).isEmpty());
  }

  /** The shorthand holds a size too, unless its whole value is a keyword such as `inherit`. */
  @Test
  void takesEachFontSizeFromAToken() {
    assertThat(declarations)
        .filteredOn(declaration ->
            declaration.property().equals("font-size")
                || (declaration.property().equals("font")
                    && !declaration.value().equals("inherit")))
        .isNotEmpty()
        .allSatisfy(declaration -> assertThat(declaration.value()).containsPattern(SIZE_TOKEN));
  }

  @Test
  void keepsTheColourOfADateOutsideTheQuietLine() {
    assertThat(declarations)
        .filteredOn(declaration -> declaration.property().equals("color"))
        .extracting(Declaration::context)
        .isNotEmpty()
        .allSatisfy(selector -> assertThat(selector).doesNotContainPattern(DATE_ELEMENT));
  }

  @Test
  void everyTokenIsUsed() {
    List<String> valuesOfRules =
        declarations.stream()
            .filter(declaration -> !declaration.isToken())
            .map(Declaration::value)
            .toList();

    assertThat(tokens(Scheme.DARK).keySet())
        .isNotEmpty()
        .allSatisfy(token ->
            assertThat(valuesOfRules).anyMatch(value -> value.contains("var(" + token + ")")));
  }

  @Test
  void holdsOnlyAsciiCharacters() {
    assertThat(source).matches("\\p{ASCII}+");
  }

  private void assertContrast(List<Pair> pairs, Scheme scheme, double minimum) {
    Map<String, String> tokens = tokens(scheme);
    SoftAssertions ratios = new SoftAssertions();
    for (Pair pair : pairs) {
      ratios
          .assertThat(
              contrast(tokens.get("--" + pair.foreground()), tokens.get("--" + pair.background())))
          .as("contrast of %s on %s, %s", pair.foreground(), pair.background(), scheme)
          .isGreaterThanOrEqualTo(minimum);
    }
    ratios.assertAll();
  }

  /** The dark values replace the light ones, as in the cascade. */
  private Map<String, String> tokens(Scheme scheme) {
    Map<String, String> tokens = new LinkedHashMap<>();
    declarations.stream()
        .filter(declaration ->
            declaration.context().equals(TOKENS)
                || (scheme == Scheme.DARK && declaration.context().equals(DARK_TOKENS)))
        .forEach(declaration -> tokens.put(declaration.property(), declaration.value()));
    return tokens;
  }

  private String withTokenValues(String text) {
    String resolved = text;
    for (Map.Entry<String, String> token : tokens(Scheme.LIGHT).entrySet()) {
      resolved = resolved.replace("var(" + token.getKey() + ")", token.getValue());
    }
    return resolved;
  }

  private static List<String> coloursTypedIn(Declaration declaration) {
    return Stream.of(declaration.value().replaceAll("var\\(--[\\w-]+\\)", " ").split("[\\s,]+"))
        .filter(word -> !word.isEmpty() && !WORD_WITHOUT_COLOUR.matcher(word).matches())
        .filter(word ->
            !(declaration.context().contains(FORCED_COLORS) && SYSTEM_COLOURS.contains(word)))
        .toList();
  }

  private static List<Declaration> parse(String css) {
    List<Declaration> declarations = new ArrayList<>();
    Deque<String> context = new ArrayDeque<>();
    int start = 0;
    for (int index = 0; index < css.length(); index++) {
      char character = css.charAt(index);
      if ("{};".indexOf(character) < 0) {
        continue;
      }
      String text = css.substring(start, index).strip().replaceAll("\\s+", " ");
      start = index + 1;
      if (character == '{') {
        context.addLast(text);
      } else {
        addDeclaration(declarations, context, text);
      }
      if (character == '}') {
        context.removeLast();
      }
    }
    return declarations;
  }

  private static void addDeclaration(
      List<Declaration> declarations, Deque<String> context, String text) {
    int colon = text.indexOf(':');
    if (colon > 0) {
      declarations.add(
          new Declaration(
              String.join(" > ", context),
              text.substring(0, colon).strip(),
              text.substring(colon + 1).strip()));
    }
  }

  /** WCAG 2.2, definition of "contrast ratio". */
  private static double contrast(String first, String second) {
    double one = luminance(first);
    double other = luminance(second);
    return (Math.max(one, other) + 0.05) / (Math.min(one, other) + 0.05);
  }

  /** WCAG 2.2, definition of "relative luminance". */
  private static double luminance(String hex) {
    assertThat(hex).matches("#[0-9a-f]{6}");
    return 0.2126 * linear(hex, 1) + 0.7152 * linear(hex, 3) + 0.0722 * linear(hex, 5);
  }

  private static double linear(String hex, int start) {
    double channel = Integer.parseInt(hex.substring(start, start + 2), 16) / 255.0;
    return channel <= 0.04045 ? channel / 12.92 : Math.pow((channel + 0.055) / 1.055, 2.4);
  }
}
