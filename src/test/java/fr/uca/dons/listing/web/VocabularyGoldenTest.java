package fr.uca.dons.listing.web;

import static org.junit.jupiter.params.provider.Arguments.arguments;

import fr.uca.dons.shared.web.GoldenPages;
import fr.uca.dons.shared.web.Pagination;
import fr.uca.dons.support.Contract;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Req;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.web.util.UriComponentsBuilder;

class VocabularyGoldenTest extends FunctionalTest {

  /** The links of a golden page are paths with no context path: the page must not change. */
  private static final Contract PATHS = new Contract("");

  private final GoldenPages pages;

  VocabularyGoldenTest(@Autowired ApplicationContext context) {
    this.pages = new GoldenPages(context);
  }

  static Stream<Arguments> pages() {
    return Stream.of(
        arguments(
            "zones",
            "listing/codes",
            new CodeListView(
                "zones",
                PATHS.path("zones"),
                List.of(
                    code("zone", "03", "Allier (03)"),
                    code("zone", "15", "Cantal (15)"),
                    code("zone", "43", "Haute-Loire (43)"),
                    code("zone", "63", "Puy-de-Dôme (63)")))),
        arguments("zone", "listing/code", item("zones", "zone", "63", "Puy-de-Dôme (63)")),
        arguments(
            "conditions",
            "listing/codes",
            new CodeListView(
                "conditions",
                PATHS.path("conditions"),
                List.of(
                    code("condition", "new", "Neuf"),
                    code("condition", "very-good", "Très bon état"),
                    code("condition", "good", "Bon état"),
                    code("condition", "fair", "État correct"),
                    code("condition", "for-parts", "Pour pièces")))),
        arguments(
            "condition",
            "listing/code",
            item("conditions", "condition", "very-good", "Très bon état")),
        arguments(
            "deliveries",
            "listing/codes",
            new CodeListView(
                "deliveries",
                PATHS.path("deliveries"),
                List.of(
                    code("delivery", "hand", "Remise en main propre uniquement"),
                    code("delivery", "shipping", "Envoi possible")))),
        arguments(
            "delivery",
            "listing/code",
            item("deliveries", "delivery", "hand", "Remise en main propre uniquement")),
        arguments(
            "keywords",
            "listing/keywords",
            new KeywordListView(
                PATHS.path("keywords"),
                Pagination.of(List.of(), List.of()),
                List.of(
                    new KeywordView(PATHS.path("keyword", "jardin"), "jardin"),
                    new KeywordView(PATHS.path("keyword", "velo"), "velo")))),
        arguments(
            "keyword",
            "listing/keyword",
            new KeywordItemView(
                PATHS.path("keyword", "jardin"),
                PATHS.path("keywords"),
                listings("keyword", "jardin"),
                "jardin")));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("pages")
  @Req({"T-07", "F-04"})
  void rendersEachVocabularyPageAsItsGoldenFile(String name, String template, Object view) {
    pages.assertMatchesGoldenFile("vocabulary-" + name, GoldenPages.Reader.VISITOR, template, view);
  }

  private static CodeView code(String row, String code, String label) {
    return new CodeView(PATHS.path(row, code), code, label);
  }

  private static CodeItemView item(String list, String row, String code, String label) {
    return new CodeItemView(
        list, PATHS.path(row, code), PATHS.path(list), listings(row, code), code, label);
  }

  /** The search of the listings with one filter: the filter has the name of the row. */
  private static String listings(String filter, String value) {
    return UriComponentsBuilder.fromPath(PATHS.path("listings"))
        .queryParam(filter, value)
        .toUriString();
  }
}
