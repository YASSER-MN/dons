package fr.uca.dons.support;

import fr.uca.dons.DonsApplication;
import java.io.IOException;
import java.util.Map;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.context.TypeExcludeFilter;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.type.classreading.MetadataReader;
import org.springframework.core.type.classreading.MetadataReaderFactory;

/**
 * Starts the application as its main method does, on a free port. For the tests that need their own
 * start: profiles, startup failures, restarts.
 */
public final class TestApplication {

  /** The four variables that the profile prod requires, with a database in memory. */
  public static final Map<String, String> PROD_VARIABLES =
      Map.of(
          "DONS_DB_URL",
              "jdbc:h2:mem:dons-prod-check;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
          "DONS_DB_USER", "dons",
          "DONS_DB_PASSWORD", "not-a-secret",
          "DONS_AUTH_KEY", "not-a-secret-not-a-secret-not-a-secret");

  private TestApplication() {}

  /** The caller closes the context. The arguments are command-line arguments. */
  public static ConfigurableApplicationContext start(String... arguments) {
    return new SpringApplicationBuilder(DonsApplication.class)
        .properties("server.port=0")
        .initializers(context ->
            context
                .getBeanFactory()
                .registerSingleton(TestComponents.class.getName(), new TestComponents()))
        .run(arguments);
  }

  public static Http http(ConfigurableApplicationContext context) {
    var environment = context.getEnvironment();
    return new Http(
        environment.getRequiredProperty("local.server.port", Integer.class),
        new Contract(environment.getProperty("server.servlet.context-path", "")));
  }

  /**
   * Keeps the test components out of the component scan. A test context of Spring Boot has such a
   * filter. An application started by hand in the test JVM has none.
   */
  private static final class TestComponents extends TypeExcludeFilter {

    @Override
    public boolean match(MetadataReader reader, MetadataReaderFactory factory) throws IOException {
      return reader.getAnnotationMetadata().isAnnotated(TestComponent.class.getName());
    }

    @Override
    public boolean equals(Object other) {
      return other instanceof TestComponents;
    }

    @Override
    public int hashCode() {
      return TestComponents.class.hashCode();
    }
  }
}
