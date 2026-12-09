package fr.uca.dons.identity.application;

import fr.uca.dons.identity.domain.User;
import fr.uca.dons.identity.domain.Username;
import fr.uca.dons.identity.domain.UsernameTakenException;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

  private final UserRepository users;
  private final PasswordEncoder encoder;
  private final Clock clock;

  UserService(UserRepository users, PasswordEncoder encoder, Clock clock) {
    this.users = users;
    this.encoder = encoder;
    this.clock = clock;
  }

  @Transactional
  public User register(Registration registration) {
    User user =
        new User(
            UUID.randomUUID(),
            new Username(registration.username()),
            registration.displayName(),
            encoder.encode(registration.password()),
            clock.instant(),
            null);
    try {
      return users.save(user);
    } catch (DuplicateKeyException refused) {
      // Only the unique constraint decides: a check before the insert would let two
      // registrations of one username pass at the same time.
      throw new UsernameTakenException();
    }
  }

  @Transactional(readOnly = true)
  public Optional<User> find(UUID id) {
    return users.findById(id);
  }
}
