package fr.uca.dons.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Compares a generated text with a tracked file. On a difference it writes the text into target: a
 * reader compares that file with its source before it becomes the tracked file.
 */
public final class GoldenFile {

  private GoldenFile() {}

  public static void assertMatches(Path golden, Path rendered, String text) {
    if (Files.exists(golden) && read(golden).equals(text)) {
      return;
    }
    write(rendered, text);
    if (!Files.exists(golden)) {
      fail("No golden file " + golden + ". The generated text is in " + rendered + ".");
    }
    assertThat(text)
        .as("The text differs from " + golden + ". The generated text is in " + rendered + ".")
        .isEqualTo(read(golden));
  }

  private static String read(Path file) {
    try {
      return Files.readString(file, StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static void write(Path file, String text) {
    try {
      Files.createDirectories(file.getParent());
      Files.writeString(file, text, StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
