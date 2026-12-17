package fr.uca.dons;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.Contract;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.PackagedApplication;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestApplication;
import fr.uca.dons.support.TestUsers;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.testcontainers.postgresql.PostgreSQLContainer;

@Tag("postgres")
class JarOnPostgresIT {

  private static final String IMAGE = "postgres:" + System.getProperty("postgres.image.version");

  private final Contract contract = new Contract("");

  /** The second process has no memory of the first: the user can only come from the server. */
  @Test
  @Req("T-03")
  void storesAUserOnTheDatabaseServer() {
    try (PostgreSQLContainer database = new PostgreSQLContainer(IMAGE)) {
      database.start();
      Map<String, String> variables =
          Map.of(
              "SPRING_PROFILES_ACTIVE", "prod",
              "DONS_DB_URL", database.getJdbcUrl(),
              "DONS_DB_USER", database.getUsername(),
              "DONS_DB_PASSWORD", database.getPassword(),
              "DONS_AUTH_KEY", TestApplication.PROD_VARIABLES.get("DONS_AUTH_KEY"));
      TestUsers.Registered user = registerIn(variables);

      try (PackagedApplication application = PackagedApplication.run(variables)) {
        Http.Response profile =
            application
                .http(contract)
                .get(
                    contract.path("user", user.id()),
                    HttpHeaders.ACCEPT,
                    MediaTypes.HAL_JSON_VALUE);

        assertThat(profile.code()).isEqualTo(200);
        assertThat(profile.contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON)).isTrue();
        assertThat(JsonPath.<String>read(profile.body(), "$.displayName"))
            .isEqualTo(user.account().username());
      }
    }
  }

  private TestUsers.Registered registerIn(Map<String, String> variables) {
    try (PackagedApplication application = PackagedApplication.run(variables)) {
      return TestUsers.register(application.http(contract), contract, "jar");
    }
  }
}
