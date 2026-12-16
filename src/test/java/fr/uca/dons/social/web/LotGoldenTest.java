package fr.uca.dons.social.web;

import fr.uca.dons.shared.web.GoldenPages;
import fr.uca.dons.shared.web.Pagination;
import fr.uca.dons.support.Contract;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestLots;
import fr.uca.dons.support.TestUsers;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;

class LotGoldenTest extends FunctionalTest {

  /** The links of a golden page are paths with no context path: the page must not change. */
  private static final Contract PATHS = new Contract("");

  private final GoldenPages pages;

  LotGoldenTest(@Autowired ApplicationContext context) {
    this.pages = new GoldenPages(context);
  }

  @Test
  void rendersTheLotPageAsItsGoldenFile() {
    pages.assertMatchesGoldenFile("lot", "social/lot", request());
  }

  @Test
  void rendersTheLotsPageAsItsGoldenFile() {
    LotView emptyOffer =
        new LotView(
            PATHS.path("lot", TestLots.CAMILLE_OFFER_ID),
            "offer",
            Instant.parse("2026-06-10T08:00:00Z"),
            PATHS.path("user", TestUsers.CAMILLE_ID),
            List.of(PATHS.path("lots", TestUsers.CAMILLE_ID)),
            List.of());

    pages.assertMatchesGoldenFile(
        "lots",
        "social/lots",
        new LotsView(
            PATHS.path("lots", TestUsers.CAMILLE_ID),
            Pagination.of(List.of(), List.of()),
            List.of(request(), emptyOffer)));
  }

  private static LotView request() {
    return new LotView(
        PATHS.path("lot", TestLots.DOMINIQUE_REQUEST_ID),
        "request",
        Instant.parse("2026-06-11T08:00:00Z"),
        PATHS.path("user", TestUsers.CAMILLE_ID),
        List.of(PATHS.path("lots", TestUsers.CAMILLE_ID)),
        List.of(
            new LotItemView(
                PATHS.path("listing", TestListings.OLD_NEWEST_ID), "Jeu de société", false),
            new LotItemView(PATHS.path("listing", TestListings.LAMP_ID), "Lampe de bureau", true)));
  }
}
