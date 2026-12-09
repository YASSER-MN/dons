package fr.uca.dons.identity.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import fr.uca.dons.identity.application.UserRepository;
import fr.uca.dons.identity.domain.User;
import fr.uca.dons.identity.domain.Username;
import fr.uca.dons.support.Req;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.test.context.ActiveProfiles;

@DataJdbcTest
// The database of the test profile, in PostgreSQL mode, not the default embedded one.
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@Import(JdbcUserRepository.class)
class UserRepositoryTest {

  private static final UUID ID = UUID.fromString("7b1f6c0e-52c4-4c59-9d53-0d6f1d1c8a11");

  // The night of the change to summer time in Paris, with microseconds: a conversion through the
  // zone of the machine or a coarser column would change the value.
  private static final Instant REGISTERED_AT = Instant.parse("2026-03-29T01:30:00.123456Z");

  private final UserRepository users;

  UserRepositoryTest(@Autowired UserRepository users) {
    this.users = users;
  }

  @Test
  @Req("F-14")
  void insertsWhenTheVersionIsNullAndUpdatesAfter() {
    User stored = users.save(user("Carol", null));

    assertThat(stored.version()).isEqualTo(0L);

    User renamed = users.save(user("Carole", stored.version()));

    assertThat(renamed.version()).isEqualTo(1L);
    assertThat(users.findById(ID)).map(User::displayName).contains("Carole");
  }

  @Test
  @Req("F-14")
  void returnsTheInstantThatWasWritten() {
    users.save(user("Carol", null));

    assertThat(users.findById(ID)).map(User::registeredAt).contains(REGISTERED_AT);
  }

  @Test
  @Req("F-14")
  void findsAUserByUsername() {
    users.save(user("Carol", null));

    assertThat(users.findByUsername(new Username("carol"))).map(User::id).contains(ID);
    assertThat(users.findByUsername(new Username("nobody"))).isEmpty();
  }

  @Test
  @Req("F-14")
  void refusesASecondUserWithTheSameUsername() {
    users.save(user("Carol", null));
    User second =
        new User(
            UUID.fromString("0c2d7f7a-8e55-4b0e-a1a3-5a4d2f6b9c22"),
            new Username("carol"),
            "Another Carol",
            "{bcrypt}not-a-hash",
            REGISTERED_AT,
            null);

    assertThatThrownBy(() -> users.save(second)).isExactlyInstanceOf(DuplicateKeyException.class);
  }

  private static User user(String displayName, Long version) {
    return new User(
        ID, new Username("carol"), displayName, "{bcrypt}not-a-hash", REGISTERED_AT, version);
  }
}
