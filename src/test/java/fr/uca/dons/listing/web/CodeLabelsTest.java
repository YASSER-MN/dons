package fr.uca.dons.listing.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.listing.domain.Condition;
import fr.uca.dons.listing.domain.Delivery;
import fr.uca.dons.listing.domain.Zone;
import fr.uca.dons.support.Req;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.context.support.ResourceBundleMessageSource;

class CodeLabelsTest {

  private record Label(String key, String french, String english) {}

  private static final Map<String, Label> LABELS =
      Stream.of(
              new Label("listing.condition.new", "Neuf", "New"),
              new Label("listing.condition.very-good", "Très bon état", "Very good"),
              new Label("listing.condition.good", "Bon état", "Good"),
              new Label("listing.condition.fair", "État correct", "Fair"),
              new Label("listing.condition.for-parts", "Pour pièces", "For parts"),
              new Label("listing.zone.03", "Allier (03)", "Allier (03)"),
              new Label("listing.zone.15", "Cantal (15)", "Cantal (15)"),
              new Label("listing.zone.43", "Haute-Loire (43)", "Haute-Loire (43)"),
              new Label("listing.zone.63", "Puy-de-Dôme (63)", "Puy-de-Dôme (63)"),
              new Label(
                  "listing.delivery.hand",
                  "Remise en main propre uniquement",
                  "Hand delivery only"),
              new Label("listing.delivery.shipping", "Envoi possible", "Shipping possible"))
          .collect(Collectors.toMap(Label::key, Function.identity()));

  private final ResourceBundleMessageSource bundles = bundles();

  static Stream<String> keysOfEachCode() {
    return Stream.of(
            Arrays.stream(Condition.values())
                .map(condition -> "listing.condition." + condition.code()),
            Arrays.stream(Zone.values()).map(zone -> "listing.zone." + zone.code()),
            Arrays.stream(Delivery.values()).map(delivery -> "listing.delivery." + delivery.code()))
        .flatMap(Function.identity());
  }

  @ParameterizedTest
  @MethodSource("keysOfEachCode")
  @Req({"F-02", "T-10"})
  void hasAFrenchAndAnEnglishLabelForEachCode(String key) {
    assertThat(LABELS).containsKey(key);
    assertThat(bundles.getMessage(key, null, Locale.FRENCH)).isEqualTo(LABELS.get(key).french());
    assertThat(bundles.getMessage(key, null, Locale.ENGLISH)).isEqualTo(LABELS.get(key).english());
  }

  private static ResourceBundleMessageSource bundles() {
    ResourceBundleMessageSource bundles = new ResourceBundleMessageSource();
    bundles.setBasename("messages");
    bundles.setDefaultEncoding(StandardCharsets.UTF_8.name());
    bundles.setFallbackToSystemLocale(false);
    return bundles;
  }
}
