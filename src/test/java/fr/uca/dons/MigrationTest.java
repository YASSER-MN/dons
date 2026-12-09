package fr.uca.dons;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Req;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

class MigrationTest {

  private static final Pattern WRITES_A_USER =
      Pattern.compile("(insert\\s+into|merge\\s+into|copy)\\s+\"?users", Pattern.CASE_INSENSITIVE);

  @Test
  @Req("S-11")
  void noMigrationUnderDbMigrationInsertsAnAccount() throws IOException {
    Resource[] migrations =
        new PathMatchingResourcePatternResolver().getResources("classpath:db/migration/**/*.sql");

    assertThat(migrations).isNotEmpty();
    for (Resource migration : migrations) {
      assertThat(migration.getContentAsString(StandardCharsets.UTF_8))
          .as(migration.getFilename())
          .doesNotContainPattern(WRITES_A_USER);
    }
  }
}
