package fr.uca.dons.shared.web;

import com.samskivert.mustache.Mustache;
import fr.uca.dons.support.GoldenFile;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import org.springframework.context.ApplicationContext;

/**
 * Renders a page template with the compiler and the lambdas of the application and a fixed view
 * model, and compares the page with its golden file. On a difference the page is in target/golden.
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
    String file = name + ".html";
    GoldenFile.assertMatches(GOLDEN.resolve(file), RENDERED.resolve(file), page);
  }
}
