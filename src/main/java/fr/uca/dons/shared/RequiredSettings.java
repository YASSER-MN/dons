package fr.uca.dons.shared;

import java.util.List;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.Profiles;

/**
 * Stops the startup of the prod profile when a setting that comes from an environment variable has
 * no value, or when the key of the authentication cookie is too short. Without this check, Spring
 * Boot binds the text of the placeholder as the value.
 */
public final class RequiredSettings implements EnvironmentPostProcessor {

  private record Setting(String key, String variable) {}

  private static final Setting AUTH_KEY = new Setting("dons.auth.key", "DONS_AUTH_KEY");

  /** Each setting of the prod profile with the environment variable that application.yml reads. */
  private static final List<Setting> SETTINGS =
      List.of(
          new Setting("spring.datasource.url", "DONS_DB_URL"),
          new Setting("spring.datasource.username", "DONS_DB_USER"),
          new Setting("spring.datasource.password", "DONS_DB_PASSWORD"),
          AUTH_KEY);

  /** The cookie signature is an HMAC with SHA-256: a key shorter than its output weakens it. */
  private static final int MINIMUM_KEY_LENGTH = 32;

  @Override
  public void postProcessEnvironment(
      ConfigurableEnvironment environment, SpringApplication application) {
    if (!environment.acceptsProfiles(Profiles.of("prod"))) {
      return;
    }
    // No message of this class holds a value: a value can be a password or a key.
    List<String> missing =
        SETTINGS.stream()
            .filter(setting -> !hasValue(environment, setting.key()))
            .map(Setting::variable)
            .toList();
    if (!missing.isEmpty()) {
      throw new IllegalStateException(
          "The prod profile needs a value in each of these environment variables: "
              + String.join(", ", missing)
              + ".");
    }
    if (environment.getRequiredProperty(AUTH_KEY.key()).length() < MINIMUM_KEY_LENGTH) {
      throw new IllegalStateException(
          "The prod profile needs at least "
              + MINIMUM_KEY_LENGTH
              + " characters in the environment variable "
              + AUTH_KEY.variable()
              + ".");
    }
  }

  private static boolean hasValue(ConfigurableEnvironment environment, String key) {
    try {
      return !environment.getRequiredProperty(key).isBlank();
    } catch (IllegalArgumentException | IllegalStateException unresolved) {
      return false;
    }
  }
}
