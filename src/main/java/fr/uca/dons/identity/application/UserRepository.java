package fr.uca.dons.identity.application;

import fr.uca.dons.identity.domain.User;
import fr.uca.dons.identity.domain.Username;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository {

  User save(User user);

  Optional<User> findById(UUID id);

  Optional<User> findByUsername(Username username);
}
