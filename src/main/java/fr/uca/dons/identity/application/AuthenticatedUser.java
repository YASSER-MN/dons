package fr.uca.dons.identity.application;

import fr.uca.dons.shared.CurrentUser;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public record AuthenticatedUser(UUID id, String username, String passwordHash)
    implements UserDetails, CurrentUser {

  // The application has no role: the owner check of each service decides.
  @Override
  public Collection<? extends GrantedAuthority> getAuthorities() {
    return List.of();
  }

  @Override
  public String getPassword() {
    return passwordHash;
  }

  @Override
  public String getUsername() {
    return username;
  }

  // A log line may print this object: the username and the hash stay out of it (S-07).
  @Override
  public String toString() {
    return "AuthenticatedUser[id=" + id + "]";
  }
}
