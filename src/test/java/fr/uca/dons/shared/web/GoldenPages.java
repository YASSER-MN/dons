package fr.uca.dons.shared.web;

import com.samskivert.mustache.Mustache;
import fr.uca.dons.support.Contract;
import fr.uca.dons.support.GoldenFile;
import fr.uca.dons.support.TestUsers;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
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

  /** The links of a golden page are paths with no context path: the page must not change. */
  private static final Contract PATHS = new Contract("");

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
  public void assertMatchesGoldenFile(String name, Reader reader, String template, Object view) {
    Map<String, Object> model = new HashMap<>(lambdas.forPage(Locale.FRENCH, reader.header));
    model.put("page", view);
    model.put("_csrf", CSRF);
    String page = compiler.loadTemplate(template).execute(model);
    String file = name + ".html";
    GoldenFile.assertMatches(GOLDEN.resolve(file), RENDERED.resolve(file), page);
  }

  /** Who reads the page: the header depends on it. No golden header marks a current section. */
  public enum Reader {
    VISITOR(
        item("rel.listings.title", PATHS.path("listings")),
        item("root.login", PATHS.path("login")),
        item("root.register", PATHS.path("user-create-form"))),
    SIGNED_IN(
        item("rel.listings.title", PATHS.path("listings")),
        item("rel.favorites.title", PATHS.path("favorites", TestUsers.CAMILLE_ID)),
        item("rel.searches.title", PATHS.path("searches", TestUsers.CAMILLE_ID)),
        item("rel.notifications.title", PATHS.path("notifications", TestUsers.CAMILLE_ID)),
        item("rel.lots.title", PATHS.path("lots", TestUsers.CAMILLE_ID)),
        item("rel.conversations.title", PATHS.path("user-conversations", TestUsers.CAMILLE_ID)),
        item("root.profile", PATHS.path("user", TestUsers.CAMILLE_ID)));

    private final HeaderView header;

    Reader(HeaderView.Item... items) {
      this.header = new HeaderView(PATHS.path("root"), List.of(items));
    }

    private static HeaderView.Item item(String name, String href) {
      return new HeaderView.Item(name, href, List.of());
    }
  }
}
