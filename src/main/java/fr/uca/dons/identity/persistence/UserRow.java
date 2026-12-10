package fr.uca.dons.identity.persistence;

import fr.uca.dons.identity.domain.User;
import fr.uca.dons.identity.domain.Username;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

// Each column is named: a derived name is quoted in upper case by the H2 dialect, and the schema
// holds lower-case names on H2 and on PostgreSQL.
@Table("users")
record UserRow(
    @Id @Column("id") UUID id,
    @Column("username") String username,
    @Column("display_name") String displayName,
    @Column("password_hash") String passwordHash,
    @Column("created_at") Instant createdAt,
    @Version @Column("version") Long version) {

  // A log line or an error page may print this object: the username and the hash stay out of it.
  @Override
  public String toString() {
    return "UserRow[id=" + id + "]";
  }

  static UserRow of(User user) {
    return new UserRow(
        user.id(),
        user.username().value(),
        user.displayName(),
        user.passwordHash(),
        user.registeredAt(),
        user.version());
  }

  User toUser() {
    return new User(id, new Username(username), displayName, passwordHash, createdAt, version);
  }
}
