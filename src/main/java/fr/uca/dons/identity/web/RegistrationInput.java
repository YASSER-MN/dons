package fr.uca.dons.identity.web;

import fr.uca.dons.identity.domain.Username;
import fr.uca.dons.shared.web.BoundedPasswordEncoder;
import fr.uca.dons.shared.web.SingleLineText;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.hateoas.InputType;

record RegistrationInput(
    @NotNull @Size(max = Username.MAX_LENGTH) @Pattern(regexp = Username.RULE) String username,
    @NotBlank @Size(max = 60) @SingleLineText String displayName,
    @NotNull
        @Size(min = 8, max = RegistrationInput.PASSWORD_MAX_LENGTH)
        @MaxUtf8Bytes(RegistrationInput.PASSWORD_MAX_LENGTH)
        @InputType("password")
        String password) {

  static final int PASSWORD_MAX_LENGTH = BoundedPasswordEncoder.MAX_UTF8_BYTES;

  // A log line or an error page may print this object: the username and the password stay out.
  @Override
  public String toString() {
    return "RegistrationInput[]";
  }
}
