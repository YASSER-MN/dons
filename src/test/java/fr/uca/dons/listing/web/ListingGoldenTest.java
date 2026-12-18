package fr.uca.dons.listing.web;

import static org.junit.jupiter.params.provider.Arguments.arguments;

import fr.uca.dons.shared.web.Choice;
import fr.uca.dons.shared.web.GoldenPages;
import fr.uca.dons.support.Contract;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.MessagingRequests;
import fr.uca.dons.support.Refusals;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestLots;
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

class ListingGoldenTest extends FunctionalTest {

  /** The links of a golden page are paths with no context path: the page must not change. */
  private static final Contract PATHS = new Contract("");

  private static final String PAGE = PATHS.path("listing", "2c7d9e41-8b3a-4f6e-9d1c-7a5b3e2f1d08");
  private static final String FORM =
      PATHS.path("listing-edit-form", "2c7d9e41-8b3a-4f6e-9d1c-7a5b3e2f1d08");
  private static final String CREATE_FORM = PATHS.path("listing-create-form");
  private static final String AUTHOR = PATHS.path("user", "0b6f8e2a-4c1d-4e7f-9a3b-5d2c1e0f8a74");
  private static final String COLLECTION = PATHS.path("listings");
  private static final String LOT_CREATE_FORM =
      UriComponentsBuilder.fromPath(
              PATHS.path("lot-create-form", "0b6f8e2a-4c1d-4e7f-9a3b-5d2c1e0f8a74"))
          .queryParam("listing", "2c7d9e41-8b3a-4f6e-9d1c-7a5b3e2f1d08")
          .build()
          .toUriString();
  private static final String CONVERSATION_FORM =
      MessagingRequests.formAbout(PATHS, "listing", "2c7d9e41-8b3a-4f6e-9d1c-7a5b3e2f1d08");
  private static final String LOGIN = Refusals.loginWithRef(PATHS.path("login"), PAGE);
  private static final String OFFER = PATHS.path("lot", TestLots.CAMILLE_OFFER_ID);

  /** Characters that the page must escape. */
  private static final String TITLE = "Chaise de l'atelier";

  private static final String DESCRIPTION = "Une chaise en hêtre, assise paillée & dossier haut.";

  /** 23:30 UTC on 31 December is 1 January in Paris, the zone of the site. */
  private static final Instant PUBLISHED_AT = Instant.parse("2026-12-31T23:30:00Z");

  private final GoldenPages pages;

  ListingGoldenTest(@Autowired ApplicationContext context) {
    this.pages = new GoldenPages(context);
  }

  static Stream<Arguments> pages() {
    return Stream.of(
        arguments(
            "listing-for-the-donor",
            GoldenPages.Reader.SIGNED_IN,
            "listing/show",
            listing("application/prs.hal-forms+json", true, List.of(), List.of(), false)),
        arguments(
            "listing-for-others",
            GoldenPages.Reader.VISITOR,
            "listing/show",
            listing("application/hal+json", false, List.of(LOGIN), List.of(), false)),
        arguments(
            "listing-for-a-reader",
            GoldenPages.Reader.SIGNED_IN,
            "listing/show",
            listing("application/hal+json", false, List.of(), List.of(CONVERSATION_FORM), false)),
        arguments(
            "listing-given",
            GoldenPages.Reader.VISITOR,
            "listing/show",
            listing("application/hal+json", false, List.of(), List.of(), true)),
        arguments(
            "listing-edit-form",
            GoldenPages.Reader.SIGNED_IN,
            "listing/edit",
            form(true, TITLE, "chaise hetre atelier", false, List.of())),
        arguments(
            "listing-edit-form-with-errors",
            GoldenPages.Reader.SIGNED_IN,
            "listing/edit",
            form(
                true,
                "",
                "chaise Hêtre",
                false,
                List.of(
                    "Le titre est obligatoire.",
                    "La liste compte au plus 10 mots-clés distincts, chacun de 1 à 30 caractères"
                        + " parmi les minuscules de a à z, les chiffres et le tiret."))),
        arguments(
            "listing-delete-only-form",
            GoldenPages.Reader.SIGNED_IN,
            "listing/edit",
            form(false, TITLE, "chaise hetre atelier", true, List.of())),
        arguments(
            "listing-create-form",
            GoldenPages.Reader.SIGNED_IN,
            "listing/create",
            createForm("", "", false, List.of())),
        arguments(
            "listing-create-form-with-errors",
            GoldenPages.Reader.SIGNED_IN,
            "listing/create",
            createForm(
                TITLE,
                "chaise Hêtre",
                true,
                List.of(
                    "La description est obligatoire.",
                    "La liste compte au plus 10 mots-clés distincts, chacun de 1 à 30 caractères"
                        + " parmi les minuscules de a à z, les chiffres et le tiret."))));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("pages")
  @Req({"T-07", "F-02"})
  void rendersEachListingPageAsItsGoldenFile(
      String name, GoldenPages.Reader reader, String template, Object view) {
    pages.assertMatchesGoldenFile(name, reader, template, view);
  }

  private static ListingPageView listing(
      String alternateType,
      boolean canEdit,
      List<String> loginToContact,
      List<String> conversationForm,
      boolean given) {
    return new ListingPageView(
        new ListingView(
            PAGE,
            alternateType,
            AUTHOR,
            COLLECTION,
            canEdit,
            FORM,
            canEdit,
            List.of(),
            List.of(),
            false,
            canEdit ? List.of(LOT_CREATE_FORM) : List.of(),
            conversationForm,
            canEdit ? List.of(OFFER) : List.of(),
            UUID.fromString("2c7d9e41-8b3a-4f6e-9d1c-7a5b3e2f1d08"),
            TITLE,
            DESCRIPTION,
            "very-good",
            "63",
            "shipping",
            List.of("chaise", "hetre", "atelier"),
            PUBLISHED_AT,
            given),
        loginToContact);
  }

  private static ListingCreateFormView createForm(
      String title, String keywords, boolean chosen, List<String> errors) {
    return new ListingCreateFormView(
        CREATE_FORM,
        COLLECTION,
        title,
        120,
        "",
        4000,
        List.of(
            new Choice("new", false),
            new Choice("very-good", false),
            new Choice("good", chosen),
            new Choice("fair", false),
            new Choice("for-parts", false)),
        List.of(
            new Choice("03", chosen),
            new Choice("15", false),
            new Choice("43", false),
            new Choice("63", false)),
        List.of(new Choice("hand", chosen), new Choice("shipping", false)),
        keywords,
        !errors.isEmpty(),
        errors);
  }

  private static ListingFormView form(
      boolean canEdit, String title, String keywords, boolean given, List<String> errors) {
    return new ListingFormView(
        FORM,
        PAGE,
        "delete",
        3,
        canEdit,
        title,
        120,
        DESCRIPTION,
        4000,
        List.of(
            new Choice("new", false),
            new Choice("very-good", true),
            new Choice("good", false),
            new Choice("fair", false),
            new Choice("for-parts", false)),
        List.of(
            new Choice("03", false),
            new Choice("15", false),
            new Choice("43", false),
            new Choice("63", true)),
        List.of(new Choice("hand", false), new Choice("shipping", true)),
        keywords,
        given,
        !errors.isEmpty(),
        errors);
  }
}
