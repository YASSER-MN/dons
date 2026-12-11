package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

import com.samskivert.mustache.Mustache;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import org.springframework.context.ApplicationContext;

/**
 * Renders a page template with the compiler and the lambdas of the application and a fixed view
 * model, and compares the page with its golden file. On a difference it writes the page into
 * target/golden: a reader compares that file with the template before it becomes the golden file.
 */
public final class GoldenPages {

  private static final Path GOLDEN = Path.of("src", "test", "resources", "golden");
  private static final Path RENDERED = Path.of("target", "golden");

  /** The request attribute of a CSRF token, with a fixed token: a real one changes each time. */
  private static final Map<String, String> CSRF =
      Map.of("parameterName", "_csrf", "token", "golden-page-csrf-token");

  private final Mustache.Compiler compiler;
  private final TemplateLambdas lambdas;

  public GoldenPages(ApplicationContext context) {
    this.compiler = context.getBean(Mustache.Compiler.class);
    this.lambdas = context.getBean(TemplateLambdas.class);
  }

  /** Renders the template in French, with the view model under the name "page". */
  public void assertMatchesGoldenFile(String name, String template, Object view) {
    Map<String, Object> model = new HashMap<>(lambdas.forLocale(Locale.FRENCH));
    model.put("page", view);
    model.put("_csrf", CSRF);
    String page = compiler.loadTemplate(template).execute(model);
    Path golden = GOLDEN.resolve(name + ".html");
    if (Files.exists(golden) && read(golden).equals(page)) {
      return;
    }
    Path rendered = RENDERED.resolve(name + ".html");
    write(rendered, page);
    if (!Files.exists(golden)) {
      fail("No golden file " + golden + ". The rendered page is in " + rendered + ".");
    }
    assertThat(page)
        .as("The page differs from " + golden + ". The rendered page is in " + rendered + ".")
        .isEqualTo(read(golden));
  }

  private static String read(Path file) {
    try {
      return Files.readString(file, StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static void write(Path file, String page) {
    try {
      Files.createDirectories(file.getParent());
      Files.writeString(file, page, StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
