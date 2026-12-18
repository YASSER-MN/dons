package fr.uca.dons.support;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;

/** Base of the functional tests: the running application on a free port, test profile. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(TestPasswords.class)
public abstract class FunctionalTest {

  public static final String BROWSER_ACCEPT =
      "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8";

  /** An API client that prefers the form templates and also takes a resource that has none. */
  public static final String API_ACCEPT =
      MediaTypes.HAL_FORMS_JSON_VALUE + ", " + MediaTypes.HAL_JSON_VALUE + ";q=0.9";

  /** RFC 7396, section 4: the media type of a merge patch document. */
  public static final String MERGE_PATCH = "application/merge-patch+json";

  @LocalServerPort private int port;

  @Value("${server.servlet.context-path:}")
  private String contextPath;

  protected Contract contract;
  protected Http http;

  @BeforeEach
  void connect() {
    contract = new Contract(contextPath);
    http = new Http(port, contract);
  }

  protected String contextPath() {
    return contextPath;
  }

  /**
   * The headers, name and value pairs, with the HTTP Basic credentials of the owner of the row's
   * example values in front when the request needs them.
   */
  protected String[] withOwnerCredentials(
      Contract.Resource resource, boolean needed, String... headers) {
    List<String> all = new ArrayList<>();
    if (needed) {
      all.addAll(List.of(HttpHeaders.AUTHORIZATION, contract.exampleOwner(resource).basic()));
    }
    all.addAll(List.of(headers));
    return all.toArray(String[]::new);
  }

  protected Http.Response readAsTheOwner(Contract.Resource resource, String... headers) {
    return http.get(contract.examplePath(resource), withOwnerCredentials(resource, true, headers));
  }
}
