package fr.uca.dons.social.web;

import fr.uca.dons.shared.web.GoldenPages;
import fr.uca.dons.shared.web.Pagination;
import fr.uca.dons.support.Contract;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.MessagingRequests;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestLots;
import fr.uca.dons.support.TestUsers;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.hateoas.MediaTypes;

class LotGoldenTest extends FunctionalTest {

  /** The links of a golden page are paths with no context path: the page must not change. */
  private static final Contract PATHS = new Contract("");

  private final GoldenPages pages;

  LotGoldenTest(@Autowired ApplicationContext context) {
    this.pages = new GoldenPages(context);
  }

  @Test
  void rendersTheLotPageAsItsGoldenFile() {
    pages.assertMatchesGoldenFile(
        "lot",
        GoldenPages.Reader.SIGNED_IN,
        "social/lot",
        new LotPageView(request(), PATHS.path("lots", TestUsers.CAMILLE_ID), "lot.collection"));
  }

  @Test
  void rendersTheLotsPageAsItsGoldenFile() {
    LotView emptyOffer =
        new LotView(
            PATHS.path("lot", TestLots.CAMILLE_OFFER_ID),
            "offer",
            Instant.parse("2026-06-10T08:00:00Z"),
            PATHS.path("user", TestUsers.CAMILLE_ID),
            PATHS.path("user", TestUsers.CAMILLE_ID),
            List.of(PATHS.path("lots", TestUsers.CAMILLE_ID)),
            List.of(PATHS.path("lot-item", TestLots.CAMILLE_OFFER_ID, "{listingId}")),
            List.of(PATHS.path("lot-edit-form", TestLots.CAMILLE_OFFER_ID)),
            List.of(),
            List.of(),
            true,
            MediaTypes.HAL_FORMS_JSON_VALUE);

    pages.assertMatchesGoldenFile(
        "lots",
        GoldenPages.Reader.SIGNED_IN,
        "social/lots",
        new LotsPageView(
            PATHS.path("lots", TestUsers.CAMILLE_ID),
            PATHS.path("lot-create-form", TestUsers.CAMILLE_ID),
            Pagination.of(List.of(), List.of()),
            List.of(request(), emptyOffer)));
  }

  @Test
  void rendersTheEditFormWithAnErrorAsItsGoldenFile() {
    pages.assertMatchesGoldenFile(
        "lot-edit-form-with-errors",
        GoldenPages.Reader.SIGNED_IN,
        "social/lot-edit-form",
        new LotEditFormView(
            PATHS.path("lot-edit-form", TestLots.DOMINIQUE_REQUEST_ID),
            PATHS.path("lot", TestLots.DOMINIQUE_REQUEST_ID),
            3,
            "add",
            "remove",
            "delete",
            List.of(
                new LotEditFormItem(TestListings.OLD_NEWEST_ID, "Jeu de société", false),
                new LotEditFormItem(TestListings.LAMP_ID, "Lampe de bureau", true)),
            List.of(
                new LotChoice(TestListings.BICYCLE_ID, "Vélo d'enfant", true),
                new LotChoice(TestListings.OLD_SECOND_ID, "Verres <à pied>", false)),
            true,
            List.of("Une annonce cochée n'est plus disponible.")));
  }

  private static LotView request() {
    return new LotView(
        PATHS.path("lot", TestLots.DOMINIQUE_REQUEST_ID),
        "request",
        Instant.parse("2026-06-11T08:00:00Z"),
        PATHS.path("user", TestUsers.DOMINIQUE_ID),
        PATHS.path("user", TestUsers.CAMILLE_ID),
        List.of(PATHS.path("lots", TestUsers.CAMILLE_ID)),
        List.of(),
        List.of(),
        List.of(MessagingRequests.formAbout(PATHS, "lot", TestLots.DOMINIQUE_REQUEST_ID)),
        List.of(
            item(TestListings.OLD_NEWEST_ID, "Jeu de société", false),
            item(TestListings.LAMP_ID, "Lampe de bureau", true)),
        false,
        MediaTypes.HAL_JSON_VALUE);
  }

  private static LotItemView item(String listingId, String title, boolean given) {
    return new LotItemView(
        PATHS.path("lot-item", TestLots.DOMINIQUE_REQUEST_ID, listingId),
        PATHS.path("listing", listingId),
        title,
        given);
  }
}
