package fr.uca.dons.identity.persistence;

import fr.uca.dons.identity.application.UserRepository;
import fr.uca.dons.identity.domain.User;
import fr.uca.dons.identity.domain.Username;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
import org.springframework.stereotype.Repository;

@Repository
class JdbcUserRepository implements UserRepository {

  private final JdbcAggregateOperations aggregates;

  JdbcUserRepository(JdbcAggregateOperations aggregates) {
    this.aggregates = aggregates;
  }

  @Override
  public User save(User user) {
    return aggregates.save(UserRow.of(user)).toUser();
  }

  @Override
  public Optional<User> findById(UUID id) {
    return Optional.ofNullable(aggregates.findById(id, UserRow.class)).map(UserRow::toUser);
  }

  @Override
  public Optional<User> findByUsername(Username username) {
    Query byUsername = Query.query(Criteria.where("username").is(username.value()));
    return aggregates.findOne(byUsername, UserRow.class).map(UserRow::toUser);
  }
}
