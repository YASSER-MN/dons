package fr.uca.dons;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Req;
import java.sql.Connection;
import java.sql.SQLException;
import javax.sql.DataSource;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.ActiveProfiles;

/**
 * The Maven profile {@code postgres} sets the URL of a PostgreSQL container, so the suite runs on
 * the database of the {@code prod} profile. The default build leaves out the tag {@code postgres}.
 */
@DataJdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Tag("postgres")
class PostgresProfileTest {

  private final DataSource dataSource;

  PostgresProfileTest(@Autowired DataSource dataSource) {
    this.dataSource = dataSource;
  }

  @Test
  @Req({"T-03", "S-04"})
  void runsOnPostgreSql() throws SQLException {
    try (Connection connection = dataSource.getConnection()) {
      assertThat(connection.getMetaData().getDatabaseProductName()).isEqualTo("PostgreSQL");
    }
  }
}
