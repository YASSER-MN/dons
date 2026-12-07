package fr.uca.dons.shared;

import java.util.Map;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.Profiles;

/**
 * Stops the startup of the prod profile when a setting that comes from an environment variable has
 * no value. Without this check, Spring Boot binds the text of the placeholder as the value.
 */
public final class RequiredSettings implements EnvironmentPostProcessor {

  /** Each setting of the prod profile with the environment variable that application.yml reads. */
  private static final Map<String, String> VARIABLES =
      Map.of(
          "spring.datasource.url", "DONS_DB_URL",
          "spring.datasource.username", "DONS_DB_USER",
          "spring.datasource.password", "DONS_DB_PASSWORD",
          "dons.auth.key", "DONS_AUTH_KEY");

  @Override
  public void postProcessEnvironment(
      ConfigurableEnvironment environment, SpringApplication application) {
    if (!environment.acceptsProfiles(Profiles.of("prod"))) {
      return;
    }
    VARIABLES.forEach((key, variable) -> {
      if (!hasValue(environment, key)) {
        // The message and the log must not hold a value: it can be a password or a key.
        throw new IllegalStateException(
            "The prod profile needs a value in the environment variable " + variable + ".");
      }
    });
  }

  private static boolean hasValue(ConfigurableEnvironment environment, String key) {
    try {
      return !environment.getRequiredProperty(key).isBlank();
    } catch (IllegalArgumentException | IllegalStateException unresolved) {
      return false;
    }
  }
}
