package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Req;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.EncodedResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;

class MessageBundlesTest {

  /** A key that only the English file lacks shows no error: the page gets the French text. */
  @ParameterizedTest
  @ValueSource(strings = {"messages", "rest-messages"})
  @Req("T-10")
  void bothLanguagesHoldTheSameKeys(String bundle) throws IOException {
    Set<String> french = keys(bundle + ".properties");
    Set<String> english = keys(bundle + "_en.properties");

    assertThat(french).isNotEmpty();
    assertThat(english).containsExactlyInAnyOrderElementsOf(french);
  }

  private static Set<String> keys(String file) throws IOException {
    return PropertiesLoaderUtils.loadProperties(
            new EncodedResource(new ClassPathResource(file), StandardCharsets.UTF_8))
        .stringPropertyNames();
  }
}
