package fr.uca.dons.shared.web;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

/**
 * Builds entity tags of the form "version-hash". The hash covers the build, the media type, the
 * language and the text form of the view model, so each representation has its own tag.
 */
@Component
public final class Validators {

  private final String buildId;

  public Validators(ObjectProvider<BuildProperties> buildProperties) {
    BuildProperties build = buildProperties.getIfAvailable();
    this.buildId = build == null || build.getTime() == null ? "dev" : build.getTime().toString();
  }

  /** Strong entity tag: the body is the same byte for byte while the tag is the same. */
  public String strong(long version, Object viewModel, MediaType representation, Locale locale) {
    return "\"" + tag(version, viewModel, representation, locale) + "\"";
  }

  /** Weak entity tag for an HTML page: a page can hold a token that changes at each render. */
  public String weak(long version, Object viewModel, MediaType representation, Locale locale) {
    return "W/\"" + tag(version, viewModel, representation, locale) + "\"";
  }

  private String tag(long version, Object viewModel, MediaType representation, Locale locale) {
    String input =
        String.join(
            "|",
            buildId,
            representation.getType() + '/' + representation.getSubtype(),
            locale.toLanguageTag(),
            viewModel.toString());
    try {
      byte[] digest =
          MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8));
      return version + "-" + HexFormat.of().formatHex(digest, 0, 12);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}
