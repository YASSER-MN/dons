package fr.uca.dons.listing.web;

import static org.junit.jupiter.params.provider.Arguments.arguments;

import fr.uca.dons.shared.web.Choice;
import fr.uca.dons.shared.web.GoldenPages;
import fr.uca.dons.shared.web.Pagination;
import fr.uca.dons.support.Contract;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Req;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.web.util.UriComponentsBuilder;

class ListingSearchGoldenTest extends FunctionalTest {

  /** The links of a golden page are paths with no context path: the page must not change. */
  private static final Contract PATHS = new Contract("");

  private static final String COLLECTION = PATHS.path("listings");
  private static final String AUTHOR = PATHS.path("user", "0b6f8e2a-4c1d-4e7f-9a3b-5d2c1e0f8a74");
  private static final String VIEWER = "7d3e9b2f-1a4c-4e8d-b6f0-2c5a8e1d3b97";
  private static final String FIRST = "2c7d9e41-8b3a-4f6e-9d1c-7a5b3e2f1d08";
  private static final String SECOND = "5e8a1f3b-2d4c-4b6e-8f0a-1c3e5d7b9f20";

  /** Characters that the page must escape, in the text of the form and in a title. */
  private static final String TEXT = "chaise & \"bois\"";

  private final GoldenPages pages;

  ListingSearchGoldenTest(@Autowired ApplicationContext context) {
    this.pages = new GoldenPages(context);
  }

  static Stream<Arguments> pages() {
    return Stream.of(
        arguments(
            "listing-search-results",
            GoldenPages.Reader.SIGNED_IN,
            new ListingSearchView(
                search(TEXT).toUriString(),
                "application/hal+json",
                "application/atom+xml",
                COLLECTION,
                TEXT,
                100,
                zones("63"),
                conditions("good"),
                deliveries(""),
                "chaise bois",
                List.of(
                    listing(FIRST, "Chaise de l'atelier", "63", "good", false),
                    listing(SECOND, "Chaise <b>pliante</b> & tabouret", "63", "good", true)),
                Pagination.of(
                    List.of(search(TEXT).queryParam("before", FIRST).toUriString()),
                    List.of(search(TEXT).queryParam("after", SECOND).toUriString())),
                List.of(PATHS.path("listing-create-form")),
                List.of(filtered(PATHS.path("search-create-form", VIEWER), TEXT).toUriString()))),
        arguments(
            "listing-search-empty",
            GoldenPages.Reader.VISITOR,
            new ListingSearchView(
                COLLECTION,
                "application/hal+json",
                "application/atom+xml",
                COLLECTION,
                "",
                100,
                zones(""),
                conditions(""),
                deliveries(""),
                "",
                List.of(),
                Pagination.of(List.of(), List.of()),
                List.of(),
                List.of())));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("pages")
  @Req({"T-07", "F-03"})
  void rendersEachSearchPageAsItsGoldenFile(
      String name, GoldenPages.Reader reader, ListingSearchView view) {
    pages.assertMatchesGoldenFile(name, reader, "listing/search", view);
  }

  private static UriComponentsBuilder search(String text) {
    return filtered(COLLECTION, text);
  }

  private static UriComponentsBuilder filtered(String path, String text) {
    return UriComponentsBuilder.fromPath(path)
        .queryParam("q", text)
        .queryParam("zone", "63")
        .queryParam("condition", "good")
        .queryParam("keyword", "chaise", "bois");
  }

  private static ListingView listing(
      String id, String title, String zone, String condition, boolean given) {
    return new ListingView(
        PATHS.path("listing", id),
        "application/hal+json",
        AUTHOR,
        COLLECTION,
        false,
        PATHS.path("listing-edit-form", id),
        false,
        List.of(),
        List.of(),
        false,
        List.of(),
        List.of(),
        List.of(),
        UUID.fromString(id),
        title,
        "Une chaise.",
        condition,
        zone,
        "hand",
        List.of("chaise", "bois"),
        Instant.parse("2026-12-31T23:30:00Z"),
        given);
  }

  private static List<Choice> zones(String selected) {
    return choices(List.of("03", "15", "43", "63"), selected);
  }

  private static List<Choice> conditions(String selected) {
    return choices(List.of("new", "very-good", "good", "fair", "for-parts"), selected);
  }

  private static List<Choice> deliveries(String selected) {
    return choices(List.of("hand", "shipping"), selected);
  }

  private static List<Choice> choices(List<String> codes, String selected) {
    return codes.stream().map(code -> new Choice(code, code.equals(selected))).toList();
  }
}
