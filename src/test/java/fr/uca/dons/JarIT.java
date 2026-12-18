package fr.uca.dons;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Contract;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.PackagedApplication;
import fr.uca.dons.support.RelationClient;
import fr.uca.dons.support.RelationClient.Page;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestApplication;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.jar.JarFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;

class JarIT {

  private final Contract contract = new Contract("");

  @Test
  @Req({"T-01", "L-01"})
  void startsWithHealthUp() {
    try (PackagedApplication application = PackagedApplication.run(Map.of())) {
      Http.Response health = application.http(contract).get(contract.health());

      assertThat(health.code()).isEqualTo(200);
      assertThat(health.body()).contains("\"status\":\"UP\"");
    }
  }

  /**
   * Reads the demo data of db/seed, which no other test may depend on, except ReadmeTest, because
   * the README gives the demo accounts. The requirement is about that data. The two titles are on
   * the first page, which holds the most recent listings.
   */
  @Test
  @Req("T-02")
  void servesTheDemoDataWithNoArgument() {
    try (PackagedApplication application = PackagedApplication.run(Map.of())) {
      RelationClient visitor = RelationClient.anonymous(application.http(contract), contract);

      Page listings = visitor.follow(visitor.root(), "dons:listings");

      assertThat(listings.code()).isEqualTo(200);
      assertThat(listings.response().contentType().equalsTypeAndSubtype(MediaTypes.HAL_JSON))
          .isTrue();
      assertThat(listings.response().header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
      assertThat(listings.<List<String>>read("$._embedded..title"))
          .contains("Chaise de jardin", "Étagère murale");
    }
  }

  /** Without the time of the build, each entity tag holds the fixed word "dev". */
  @Test
  void holdsBuildInformation() throws IOException {
    Properties build = new Properties();

    try (JarFile jar = new JarFile(PackagedApplication.JAR.toFile());
        InputStream entry = jar.getInputStream(jar.getEntry("META-INF/build-info.properties"))) {
      build.load(entry);
    }

    assertThat(build.getProperty("build.time")).matches("\\d{4}-\\d{2}-\\d{2}T[0-9:.]+Z");
  }

  @ParameterizedTest
  @ValueSource(strings = {"DONS_DB_URL", "DONS_DB_USER", "DONS_DB_PASSWORD", "DONS_AUTH_KEY"})
  @Req("T-03")
  void stopsAndNamesTheMissingVariable(String missing) {
    Map<String, String> variables = new HashMap<>(TestApplication.PROD_VARIABLES);
    variables.put("SPRING_PROFILES_ACTIVE", "prod");
    variables.remove(missing);

    try (PackagedApplication application = PackagedApplication.run(variables)) {
      PackagedApplication.Exit exit = application.exit();

      assertThat(exit.code()).isEqualTo(1);
      assertThat(exit.output()).contains("environment variables: " + missing + ".");
    }
  }
}
