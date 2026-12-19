package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Contract;
import fr.uca.dons.support.ContractHeader;
import fr.uca.dons.support.Req;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.ResourceBundleMessageSource;
import org.springframework.http.HttpStatusCode;

class ErrorTitlesTest {

  private record Title(int status, String english, String french) {}

  /** RFC 9110 status phrases, and the French titles that the owner of the project fixed. */
  private static final List<Title> TITLES =
      List.of(
          new Title(400, "Bad Request", "Requête incorrecte"),
          new Title(401, "Unauthorized", "Authentification requise"),
          new Title(403, "Forbidden", "Interdit"),
          new Title(404, "Not Found", "Non trouvé"),
          new Title(405, "Method Not Allowed", "Méthode non autorisée"),
          new Title(406, "Not Acceptable", "Non acceptable"),
          new Title(409, "Conflict", "Conflit"),
          new Title(410, "Gone", "Ressource supprimée"),
          new Title(412, "Precondition Failed", "Précondition échouée"),
          new Title(413, "Content Too Large", "Contenu trop volumineux"),
          new Title(415, "Unsupported Media Type", "Type de média non pris en charge"),
          new Title(422, "Unprocessable Content", "Contenu non traitable"),
          new Title(428, "Precondition Required", "Précondition requise"),
          new Title(500, "Internal Server Error", "Erreur interne du serveur"),
          new Title(501, "Not Implemented", "Méthode non implémentée"));

  private final ErrorTitles titles = new ErrorTitles(bundles());

  @Test
  @Req({"H-13", "T-10"})
  void hasAFrenchAndAnEnglishTitleForEachErrorStatusOfTheContract() {
    List<Integer> errorStatuses =
        Stream.concat(
                new Contract("").all().stream().flatMap(row -> row.statuses().stream()),
                ContractHeader.STATUSES.stream())
            .filter(status -> status >= 400)
            .distinct()
            .sorted()
            .toList();

    assertThat(errorStatuses)
        .containsExactlyElementsOf(TITLES.stream().map(Title::status).toList());
    for (Title expected : TITLES) {
      HttpStatusCode status = HttpStatusCode.valueOf(expected.status());
      assertThat(titles.of(status, Locale.ENGLISH)).isEqualTo(expected.english());
      assertThat(titles.of(status, Locale.FRENCH)).isEqualTo(expected.french());
      assertThat(expected.french()).isNotEqualTo(expected.english());
    }
  }

  @Test
  @Req("H-13")
  void returnsTheStatusPhraseWhenAStatusHasNoMessageKey() {
    HttpStatusCode status = HttpStatusCode.valueOf(503);

    assertThat(titles.of(status, Locale.ENGLISH)).isEqualTo("Service Unavailable");
    assertThat(titles.of(status, Locale.FRENCH)).isEqualTo("Service Unavailable");
  }

  private static ResourceBundleMessageSource bundles() {
    ResourceBundleMessageSource bundles = new ResourceBundleMessageSource();
    bundles.setBasename("messages");
    bundles.setDefaultEncoding(StandardCharsets.UTF_8.name());
    bundles.setFallbackToSystemLocale(false);
    return bundles;
  }
}
