package fr.uca.dons.support;

import java.util.ArrayList;
import java.util.List;
import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.PreparedStatementCreator;
import org.springframework.jdbc.core.PreparedStatementSetter;
import org.springframework.jdbc.core.ResultSetExtractor;
import org.springframework.jdbc.core.SqlProvider;

/**
 * Asks PostgreSQL for the plan of each query with named parameters before it runs, with the same
 * values. The plan is that of the statement the repository sends, not of a copy of its SQL.
 */
public class QueryPlans extends JdbcTemplate {

  private final List<String> lines = new ArrayList<>();

  public QueryPlans(DataSource dataSource) {
    super(dataSource);
  }

  /** The plans of the queries of one repository call, one node or condition on each line. */
  public String of(Runnable repositoryCall) {
    lines.clear();
    repositoryCall.run();
    return String.join("\n", lines);
  }

  /** The creator of a statement with named parameters also gives its SQL and binds its values. */
  @Override
  public <T> T query(PreparedStatementCreator creator, ResultSetExtractor<T> extractor) {
    lines.addAll(
        query(
            "explain " + ((SqlProvider) creator).getSql(),
            (PreparedStatementSetter) creator,
            (result, row) -> result.getString(1)));
    return super.query(creator, extractor);
  }
}
