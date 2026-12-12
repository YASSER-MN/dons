package fr.uca.dons.shared.web;

import java.nio.charset.StandardCharsets;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Refuses to match a password longer than bcrypt reads: bcrypt's matches ignores the bytes after
 * the 72nd, so a longer password would match on its first 72 bytes alone.
 */
public final class BoundedPasswordEncoder implements PasswordEncoder {

  /** bcrypt's encode refuses more bytes than this. */
  public static final int MAX_UTF8_BYTES = 72;

  private final PasswordEncoder encoder;

  BoundedPasswordEncoder(PasswordEncoder encoder) {
    this.encoder = encoder;
  }

  @Override
  public String encode(CharSequence rawPassword) {
    return encoder.encode(rawPassword);
  }

  @Override
  public boolean matches(CharSequence rawPassword, String encodedPassword) {
    if (rawPassword != null
        && rawPassword.toString().getBytes(StandardCharsets.UTF_8).length > MAX_UTF8_BYTES) {
      return false;
    }
    return encoder.matches(rawPassword, encodedPassword);
  }

  @Override
  public boolean upgradeEncoding(String encodedPassword) {
    return encoder.upgradeEncoding(encodedPassword);
  }
}
