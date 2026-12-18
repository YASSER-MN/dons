package fr.uca.dons.identity.web;

import static org.junit.jupiter.params.provider.Arguments.arguments;

import fr.uca.dons.shared.web.GoldenPages;
import fr.uca.dons.support.Contract;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Req;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.hateoas.Link;

class IdentityGoldenTest extends FunctionalTest {

  /** The links of a golden page are paths with no context path: the page must not change. */
  private static final Contract PATHS = new Contract("");

  private static final String USER_ID = "0b6f8e2a-4c1d-4e7f-9a3b-5d2c1e0f8a74";

  /** Characters that the page must escape. */
  private static final String DISPLAY_NAME = "Rodin <b>l'atelier</b> & \"fils\"";

  /** 23:30 UTC on 31 December is 1 January in Paris, the zone of the site. */
  private static final Instant REGISTERED_AT = Instant.parse("2026-12-31T23:30:00Z");

  private final GoldenPages pages;

  IdentityGoldenTest(@Autowired ApplicationContext context) {
    this.pages = new GoldenPages(context);
  }

  static Stream<Arguments> pages() {
    String login = PATHS.path("login");
    String form = PATHS.path("user-create-form");
    return Stream.of(
        arguments(
            "login", GoldenPages.Reader.VISITOR, "identity/login", new LoginView(login, false)),
        arguments(
            "login-failed",
            GoldenPages.Reader.VISITOR,
            "identity/login",
            new LoginView(login, true)),
        arguments(
            "registration-empty",
            GoldenPages.Reader.VISITOR,
            "identity/register",
            new RegistrationFormView(form, "", "", false, List.of())),
        arguments(
            "registration-with-errors",
            GoldenPages.Reader.VISITOR,
            "identity/register",
            new RegistrationFormView(
                form,
                "Rodin<",
                DISPLAY_NAME,
                true,
                List.of(
                    "L'identifiant compte 3 à 30 caractères parmi les minuscules de a à z, les"
                        + " chiffres, le tiret et le tiret bas.",
                    "Le mot de passe compte 8 à 72 caractères."))),
        arguments(
            "user-profile",
            GoldenPages.Reader.VISITOR,
            "identity/show",
            new UserView(PATHS.path("user", USER_ID), null, DISPLAY_NAME, REGISTERED_AT)),
        arguments(
            "user-profile-for-the-owner",
            GoldenPages.Reader.SIGNED_IN,
            "identity/show",
            new UserView(
                PATHS.path("user", USER_ID), linksOfTheOwner(), DISPLAY_NAME, REGISTERED_AT)));
  }

  private static OwnerLinks linksOfTheOwner() {
    return new OwnerLinks(
        Link.of(PATHS.path("favorites", USER_ID)),
        Link.of(PATHS.path("searches", USER_ID)),
        Link.of(PATHS.path("notifications", USER_ID)),
        Link.of(PATHS.path("lots", USER_ID)),
        Link.of(PATHS.path("user-conversations", USER_ID)));
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("pages")
  @Req({"T-07", "S-03"})
  void rendersEachIdentityPageAsItsGoldenFile(
      String name, GoldenPages.Reader reader, String template, Object view) {
    pages.assertMatchesGoldenFile(name, reader, template, view);
  }
}
