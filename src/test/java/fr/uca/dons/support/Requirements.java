package fr.uca.dons.support;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Reads the requirement table of docs/spec/requirements.md. */
public final class Requirements {

  private static final Path FILE = Path.of("docs", "spec", "requirements.md");
  private static final Pattern ROW =
      Pattern.compile("^\\| ([A-Z]-\\d{2}) \\| .* \\| (planned|done) \\|$");

  private static final Pattern ID_CELL = Pattern.compile("^\\|\\s*[A-Z]-\\d+\\s*\\|");

  public record Requirement(String id, boolean done) {}

  private Requirements() {}

  public static List<Requirement> all() {
    try (var lines = Files.lines(FILE)) {
      return parse(lines);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  public static List<Requirement> parse(Stream<String> lines) {
    return lines
        .filter(line -> ID_CELL.matcher(line).find())
        .map(ROW::matcher)
        .peek(row -> {
          if (!row.matches()) {
            throw new IllegalArgumentException("The requirement row is not well formed.");
          }
        })
        .map(row -> new Requirement(row.group(1), row.group(2).equals("done")))
        .toList();
  }
}
