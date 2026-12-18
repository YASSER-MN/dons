package fr.uca.dons.shared.web;

import static org.junit.jupiter.params.provider.Arguments.arguments;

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

class PageGoldenTest extends FunctionalTest {

  /** The links of a golden page are paths with no context path: the page must not change. */
  private static final Contract PATHS = new Contract("");

  private final GoldenPages pages;

  PageGoldenTest(@Autowired ApplicationContext context) {
    this.pages = new GoldenPages(context);
  }

  static Stream<Arguments> pages() {
    String root = PATHS.path("root");
    return Stream.of(
        arguments(
            "root-anonymous",
            GoldenPages.Reader.VISITOR,
            "root/show",
            new RootView(
                root,
                PATHS.path("listings"),
                vocabularies(),
                null,
                PATHS.path("login"),
                PATHS.path("user-create-form"),
                null,
                true,
                false)),
        arguments(
            "root-authenticated",
            GoldenPages.Reader.SIGNED_IN,
            "root/show",
            new RootView(
                root,
                PATHS.path("listings"),
                vocabularies(),
                PATHS.path("me"),
                null,
                null,
                PATHS.path("logout"),
                false,
                true)),
        arguments(
            "relation",
            GoldenPages.Reader.VISITOR,
            "relation/show",
            new RelationView(
                "Utilisateur authentifié",
                "Ce lien mène au profil de l'utilisateur <me> & \"moi\".")),
        arguments(
            "problem-type",
            GoldenPages.Reader.VISITOR,
            "problem/show",
            new ProblemTypeView(
                "Requête invalide",
                "Le membre errors donne le pointeur & la raison <de l'erreur>.")),
        arguments(
            "error-page",
            GoldenPages.Reader.VISITOR,
            "error/page",
            new ErrorView(404, "Non trouvé")));
  }

  private static List<RootView.Vocabulary> vocabularies() {
    return Stream.of("keywords", "zones", "conditions", "deliveries")
        .map(name -> new RootView.Vocabulary(name, PATHS.path(name)))
        .toList();
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("pages")
  @Req({"T-07", "S-03"})
  void rendersEachPageAsItsGoldenFile(
      String name, GoldenPages.Reader reader, String template, Object view) {
    pages.assertMatchesGoldenFile(name, reader, template, view);
  }
}
