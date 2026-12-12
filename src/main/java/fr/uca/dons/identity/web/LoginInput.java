package fr.uca.dons.identity.web;

import fr.uca.dons.identity.domain.Username;
import jakarta.validation.constraints.Size;

record LoginInput(
    @Size(max = Username.MAX_LENGTH) String username,
    @Size(max = RegistrationInput.PASSWORD_MAX_LENGTH)
        @MaxUtf8Bytes(RegistrationInput.PASSWORD_MAX_LENGTH)
        String password) {

  // A log line or an error page may print this object: the username and the password stay out.
  @Override
  public String toString() {
    return "LoginInput[]";
  }
}
