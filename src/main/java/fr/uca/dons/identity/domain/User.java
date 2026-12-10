package fr.uca.dons.identity.domain;

import java.time.Instant;
import java.util.UUID;

// The version is null until the user is stored for the first time.
public record User(
    UUID id,
    Username username,
    String displayName,
    String passwordHash,
    Instant registeredAt,
    Long version) {

  // A log line or an error page may print this object: the username and the hash stay out of it.
  @Override
  public String toString() {
    return "User[id=" + id + "]";
  }
}
