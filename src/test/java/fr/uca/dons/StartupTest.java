package fr.uca.dons;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import fr.uca.dons.support.Contract;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestApplication;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.Location;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Profiles;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

class StartupTest {

  private static final Map<String, String> PROD_VARIABLES =
      Map.of(
          "DONS_DB_URL",
              "jdbc:h2:mem:dons-prod-check;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
          "DONS_DB_USER", "dons",
          "DONS_DB_PASSWORD", "not-a-secret",
          "DONS_AUTH_KEY", "not-a-secret-not-a-secret-not-a-secret");

  private static final String KEY_OF_31_CHARACTERS = "short-key-of-31-characters-0000";

  @Test
  @Req({"T-01", "T-02"})
  void startsTheDevProfileWithHealthUpWhenNoProfileIsGiven() {
    try (ConfigurableApplicationContext context = TestApplication.start()) {
      Http http = TestApplication.http(context);

      Http.Response health = http.get(healthPath(context));

      assertThat(context.getEnvironment().acceptsProfiles(Profiles.of("dev"))).isTrue();
      assertThat(context.getEnvironment().getProperty("spring.datasource.url"))
          .startsWith("jdbc:h2:mem:");
      assertThat(health.code()).isEqualTo(200);
      assertThat(health.body()).contains("\"status\":\"UP\"");
    }
  }

  @Test
  @Req({"T-03", "S-11"})
  void startsTheProdProfileWhenTheFourVariablesAreSet() {
    try (ConfigurableApplicationContext context = TestApplication.start(prodArguments(null))) {
      Http.Response health = TestApplication.http(context).get(healthPath(context));

      assertThat(context.getEnvironment().acceptsProfiles(Profiles.of("prod"))).isTrue();
      assertThat(context.getEnvironment().getProperty("spring.datasource.url"))
          .isEqualTo(PROD_VARIABLES.get("DONS_DB_URL"));
      assertThat(health.code()).isEqualTo(200);
      assertThat(health.body()).contains("\"status\":\"UP\"");
      assertThat(context.getBeansOfType(InMemoryUserDetailsManager.class)).isEmpty();
      assertThat(flywayLocations(context)).isNotEmpty().doesNotContain("classpath:db/seed");
      assertThat(
              context
                  .getBean(JdbcClient.class)
                  .sql("select count(*) from users")
                  .query(Long.class)
                  .single())
          .isEqualTo(0L);
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"DONS_DB_URL", "DONS_DB_USER", "DONS_DB_PASSWORD", "DONS_AUTH_KEY"})
  @Req("T-03")
  @ExtendWith(OutputCaptureExtension.class)
  void stopsAtStartupAndNamesTheVariableWhenOneProdVariableIsMissing(
      String missing, CapturedOutput output) {
    assertThatThrownBy(() -> TestApplication.start(prodArguments(missing)).close())
        .hasMessageContaining(missing);
    assertThat(output.getAll()).contains(missing);
  }

  @ParameterizedTest
  @ValueSource(strings = {"DONS_DB_URL", "DONS_DB_USER", "DONS_DB_PASSWORD", "DONS_AUTH_KEY"})
  @Req("T-03")
  void stopsAtStartupAndNamesTheVariableWhenOneProdVariableIsBlank(String blank) {
    String[] arguments =
        Stream.concat(Arrays.stream(prodArguments(blank)), Stream.of("--" + blank + "= "))
            .toArray(String[]::new);

    assertThatThrownBy(() -> TestApplication.start(arguments).close()).hasMessageContaining(blank);
  }

  @Test
  @Req("T-03")
  @ExtendWith(OutputCaptureExtension.class)
  void keepsTheValueOfAVariableOutOfTheStartupMessage(CapturedOutput output) {
    String[] arguments =
        Stream.concat(
                Arrays.stream(prodArguments("DONS_DB_PASSWORD")),
                Stream.of("--DONS_DB_PASSWORD=hidden${part}value"))
            .toArray(String[]::new);

    assertThatThrownBy(() -> TestApplication.start(arguments).close())
        .hasMessageContaining("DONS_DB_PASSWORD")
        .hasMessageNotContaining("hidden");
    assertThat(output.getAll()).doesNotContain("hidden");
  }

  @Test
  @Req("T-03")
  void namesEveryMissingProdVariableInOneMessageInAFixedOrder() {
    assertThatThrownBy(() -> TestApplication.start("--spring.profiles.active=prod").close())
        .hasMessageContaining("DONS_DB_URL, DONS_DB_USER, DONS_DB_PASSWORD, DONS_AUTH_KEY");
  }

  @Test
  @Req("T-03")
  void stopsAtStartupWhenTheAuthKeyIsShorterThan32Characters() {
    assertThatThrownBy(() -> TestApplication.start(prodArgumentsWithTheShortKey()).close())
        .hasMessageContaining("DONS_AUTH_KEY")
        .hasMessageContaining("32");
  }

  @Test
  @Req("T-03")
  @ExtendWith(OutputCaptureExtension.class)
  void keepsTheAuthKeyOutOfTheStartupMessageWhenItIsTooShort(CapturedOutput output) {
    assertThatThrownBy(() -> TestApplication.start(prodArgumentsWithTheShortKey()).close())
        .hasMessageNotContaining("short-key");
    assertThat(output.getAll()).doesNotContain("short-key");
  }

  @Test
  @Req("S-11")
  void setsNoPasswordOfTheDefaultUser() {
    try (ConfigurableApplicationContext dev = TestApplication.start()) {
      assertThat(dev.getEnvironment().containsProperty("spring.security.user.password")).isFalse();
    }
    try (ConfigurableApplicationContext prod = TestApplication.start(prodArguments(null))) {
      assertThat(prod.getEnvironment().containsProperty("spring.security.user.password")).isFalse();
    }
  }

  @Test
  @Req("S-11")
  @ExtendWith(OutputCaptureExtension.class)
  void logsNoGeneratedPasswordAndCreatesNoDefaultAccountAtStartup(CapturedOutput output) {
    try (ConfigurableApplicationContext context = TestApplication.start()) {
      assertThat(output.getAll()).contains("Tomcat started on port");
      assertThat(output.getAll()).doesNotContainIgnoringCase("generated security password");
      assertThat(context.getBeansOfType(InMemoryUserDetailsManager.class)).isEmpty();
    }
  }

  @Test
  @Req("T-02")
  void runsFlywayWithTheSeedLocationInDevAndTheFixtureLocationInTest() {
    try (ConfigurableApplicationContext dev = TestApplication.start()) {
      assertThat(flywayLocations(dev))
          .contains("classpath:db/seed")
          .doesNotContain("classpath:db/testdata");
    }
    try (ConfigurableApplicationContext test =
        TestApplication.start("--spring.profiles.active=test")) {
      assertThat(flywayLocations(test))
          .contains("classpath:db/testdata")
          .doesNotContain("classpath:db/seed");
    }
  }

  private static String[] prodArguments(String missing) {
    return Stream.concat(
            Stream.of("--spring.profiles.active=prod"),
            PROD_VARIABLES.entrySet().stream()
                .filter(variable -> !variable.getKey().equals(missing))
                .map(variable -> "--" + variable.getKey() + "=" + variable.getValue()))
        .toArray(String[]::new);
  }

  private static String[] prodArgumentsWithTheShortKey() {
    return Stream.concat(
            Arrays.stream(prodArguments("DONS_AUTH_KEY")),
            Stream.of("--DONS_AUTH_KEY=" + KEY_OF_31_CHARACTERS))
        .toArray(String[]::new);
  }

  private static String healthPath(ConfigurableApplicationContext context) {
    return new Contract(context.getEnvironment().getProperty("server.servlet.context-path", ""))
        .health();
  }

  private static List<String> flywayLocations(ConfigurableApplicationContext context) {
    Location[] locations = context.getBean(Flyway.class).getConfiguration().getLocations();
    return Arrays.stream(locations).map(Location::toString).toList();
  }
}
