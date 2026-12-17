package fr.uca.dons.support;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.hateoas.UriTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

/**
 * An API client that knows the root URL, the names of the relations and the names of the form
 * templates, and no other URL. It records each write that it sends.
 */
public final class RelationClient {

  /** A write that the client sent: its method and the row of the contract that its URL fits. */
  public record Write(HttpMethod method, String row) {}

  /** The answer to one request, with the URL that the client asked. */
  public record Page(URI url, Http.Response response) {

    public int code() {
      return response.code();
    }

    public <T> T read(String jsonPath) {
      return JsonPath.read(response.body(), jsonPath);
    }
  }

  private final Http http;
  private final Contract contract;
  private final TestUsers.Account account;
  private final Set<Write> writes;

  private RelationClient(
      Http http, Contract contract, TestUsers.Account account, Set<Write> writes) {
    this.http = http;
    this.contract = contract;
    this.account = account;
    this.writes = writes;
  }

  public static RelationClient anonymous(Http http, Contract contract) {
    return new RelationClient(http, contract, null, new LinkedHashSet<>());
  }

  /**
   * A client with the credentials of an account, which records its writes with those of this one.
   */
  public RelationClient as(TestUsers.Account user) {
    return new RelationClient(http, contract, user, writes);
  }

  public TestUsers.Account account() {
    return account;
  }

  public Set<Write> writes() {
    return writes;
  }

  public Page root() {
    return get(URI.create(http.url(contract.path("root"))), FunctionalTest.API_ACCEPT);
  }

  /** Reads a page again: the answer to a PUT has no entity tag (RFC 9110, section 9.3.4). */
  public Page reload(Page page) {
    return get(page.url(), FunctionalTest.API_ACCEPT);
  }

  public Page follow(Page from, String relation) {
    return follow(from, relation, Map.of());
  }

  public Page follow(Page from, String relation, Map<String, Object> variables) {
    return get(target(from, relation, variables), FunctionalTest.API_ACCEPT);
  }

  public Page followEmbedded(Page from, String hrefJsonPath) {
    return get(from.url().resolve(from.<String>read(hrefJsonPath)), FunctionalTest.API_ACCEPT);
  }

  public Page followLocation(Page from) {
    String location = from.response().header(HttpHeaders.LOCATION);
    return get(from.url().resolve(location), FunctionalTest.API_ACCEPT);
  }

  /**
   * A template with another target gets no {@code If-Match}: the entity tag at hand is the one of
   * the page, not of that target.
   */
  public Page submit(Page from, String template, Map<String, Object> values) {
    Map<String, Object> form = from.read("$._templates['" + template + "']");
    assertFills(from, template, values);
    HttpMethod method = HttpMethod.valueOf((String) form.get("method"));
    URI target = from.url().resolve((String) form.getOrDefault("target", from.url().toString()));
    List<String> headers = new ArrayList<>();
    if (form.get("contentType") instanceof String contentType) {
      headers.addAll(List.of(HttpHeaders.CONTENT_TYPE, contentType));
    }
    if (target.equals(from.url()) && !method.equals(HttpMethod.POST)) {
      from.response()
          .headerValues(HttpHeaders.ETAG)
          .forEach(tag -> headers.addAll(List.of(HttpHeaders.IF_MATCH, tag)));
    }
    String body = values.isEmpty() ? null : JsonPath.parse(values).jsonString();
    return write(method, target, body, headers);
  }

  /** Sends a method with no body to a link, when the documentation of its relation names it. */
  public Page send(HttpMethod method, Page from, String relation, Map<String, Object> variables) {
    assertThat(documentation(from, relation).response().body())
        .as("documentation of %s", relation)
        .contains(method.name());
    return write(method, target(from, relation, variables), null, List.of());
  }

  private static void assertFills(Page from, String template, Map<String, Object> values) {
    String properties = "$._templates['" + template + "'].properties";
    assertThat(from.<List<String>>read(properties + "[*].name"))
        .as("properties of the template %s", template)
        .containsAll(values.keySet());
    assertThat(values.keySet())
        .as("values of the template %s", template)
        .containsAll(from.<List<String>>read(properties + "[?(@.required == true)].name"));
  }

  /** The page that the compact URI of a relation leads to (RFC 8288, section 2.1.2). */
  private Page documentation(Page from, String relation) {
    String[] prefixAndName = relation.split(":");
    List<String> curies =
        from.read("$._links.curies[?(@.name == '" + prefixAndName[0] + "')].href");
    URI page = UriTemplate.of(curies.getFirst()).expand(Map.of("rel", prefixAndName[1]));
    return get(from.url().resolve(page), MediaType.TEXT_HTML_VALUE);
  }

  private static URI target(Page from, String relation, Map<String, Object> variables) {
    String href = from.read("$._links['" + relation + "'].href");
    return from.url().resolve(UriTemplate.of(href).expand(variables));
  }

  private Page get(URI url, String accept) {
    return new Page(url, http.get(url, headers(accept, List.of())));
  }

  private Page write(HttpMethod method, URI url, String body, List<String> headers) {
    contract.rowsOf(url.getRawPath()).forEach(row -> writes.add(new Write(method, row)));
    return new Page(
        url, http.send(method, url.toString(), body, headers(FunctionalTest.API_ACCEPT, headers)));
  }

  private String[] headers(String accept, List<String> others) {
    List<String> all = new ArrayList<>(List.of(HttpHeaders.ACCEPT, accept));
    if (account != null) {
      all.addAll(List.of(HttpHeaders.AUTHORIZATION, account.basic()));
    }
    all.addAll(others);
    return all.toArray(String[]::new);
  }
}
