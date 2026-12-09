package fr.uca.dons.identity.application;

import fr.uca.dons.identity.domain.Username;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
class AccountDetailsService implements UserDetailsService {

  private final UserRepository users;

  AccountDetailsService(UserRepository users) {
    this.users = users;
  }

  // A text that is not a username names no user: the caller sees one failure for both (S-07).
  @Override
  public UserDetails loadUserByUsername(String username) {
    Username name;
    try {
      name = new Username(username);
    } catch (IllegalArgumentException notAUsername) {
      throw new UsernameNotFoundException("No such user");
    }
    return users
        .findByUsername(name)
        .map(user -> new AuthenticatedUser(user.id(), user.username().value(), user.passwordHash()))
        .orElseThrow(() -> new UsernameNotFoundException("No such user"));
  }
}
