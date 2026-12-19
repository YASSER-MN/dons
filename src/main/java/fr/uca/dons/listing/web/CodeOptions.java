package fr.uca.dons.listing.web;

import fr.uca.dons.listing.domain.Condition;
import fr.uca.dons.listing.domain.Delivery;
import fr.uca.dons.listing.domain.Zone;
import fr.uca.dons.shared.web.TemplateOptions;
import java.util.Arrays;
import java.util.stream.Stream;
import org.springframework.hateoas.mediatype.hal.forms.HalFormsConfiguration;
import org.springframework.hateoas.mediatype.hal.forms.HalFormsOptions;
import org.springframework.hateoas.mediatype.hal.forms.HalFormsPromptedValue;
import org.springframework.stereotype.Component;

/**
 * Each code of a list property of {@link ListingInput} and of {@link PublicationInput}, with its
 * label as the prompt. The prompt is a bundle key that the library resolves at each rendering, in
 * the language of the request.
 */
@Component
public class CodeOptions implements TemplateOptions {

  @Override
  public HalFormsConfiguration addTo(HalFormsConfiguration configuration) {
    return withCodes(withCodes(configuration, PublicationInput.class), ListingInput.class);
  }

  /**
   * The library keys the options by input type, so each input record with the properties {@code
   * condition}, {@code zone} and {@code delivery} needs its own call.
   */
  public static HalFormsConfiguration withCodes(
      HalFormsConfiguration configuration, Class<?> input) {
    return configuration
        .withOptions(
            input,
            "condition",
            property -> inline("condition", Arrays.stream(Condition.values()).map(Condition::code)))
        .withOptions(
            input, "zone", property -> inline("zone", Arrays.stream(Zone.values()).map(Zone::code)))
        .withOptions(
            input,
            "delivery",
            property -> inline("delivery", Arrays.stream(Delivery.values()).map(Delivery::code)));
  }

  private static HalFormsOptions inline(String list, Stream<String> codes) {
    return HalFormsOptions.inline(
        codes
            .map(code -> HalFormsPromptedValue.ofI18ned("listing." + list + "." + code, code))
            .toArray());
  }
}
