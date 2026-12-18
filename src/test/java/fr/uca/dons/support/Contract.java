package fr.uca.dons.support;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriTemplate;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;

/**
 * Reads docs/design/resources.yaml. The only place of the tests that knows a path. Each path it
 * returns starts with the configured context path.
 */
public final class Contract {

  public static final List<HttpMethod> READS = List.of(HttpMethod.GET, HttpMethod.HEAD);

  private static final Path FILE = Path.of("docs", "design", "resources.yaml");

  /** The file names its media, cache and tag sets once and refers to them in each row. */
  private static final int ALIAS_LIMIT = 1000;

  private static final String HEALTH = "/actuator/health";
  private static final String UNKNOWN = "/no-such-resource";
  private static final String SERVER_ERROR = "/error";
  private static final List<String> NOT_NEGOTIATED = List.of("/assets/**", "/actuator/**");

  /** The value of {@code consumes} for a method that takes no body. */
  private static final String NO_BODY = "none";

  private static final String PUBLIC = "public";
  private static final String OWNER = "owner";
  private static final String REQUIRED = "required";
  private static final List<String> AUTHENTICATED_TEMPLATES = List.of(OWNER, "user");

  /**
   * One fixture value for each path variable of a row, that no test writes and that belongs to the
   * owner of its row ({@link #exampleOwner}). The favourite form keeps its favourite: a POST with
   * no action adds a pair that exists.
   */
  private static final Map<String, List<String>> EXAMPLE_VALUES =
      Map.ofEntries(
          Map.entry("user", List.of(TestUsers.CAMILLE_ID)),
          Map.entry("listing", List.of(TestListings.BICYCLE_ID)),
          Map.entry("listing-edit-form", List.of(TestListings.BICYCLE_ID)),
          Map.entry("relation", List.of("me")),
          Map.entry("problem", List.of("validation")),
          Map.entry("zone", List.of("15")),
          Map.entry("condition", List.of("good")),
          Map.entry("delivery", List.of("hand")),
          Map.entry("keyword", List.of(TestListings.LASTING_KEYWORDS.get(0))),
          Map.entry("favorites", List.of(TestUsers.CAMILLE_ID)),
          Map.entry("favorite", List.of(TestUsers.CAMILLE_ID, TestListings.PERCENT_ID)),
          Map.entry("favorite-form", List.of(TestUsers.CAMILLE_ID, TestListings.PERCENT_ID)),
          Map.entry("searches", List.of(TestUsers.CAMILLE_ID)),
          Map.entry("search-create-form", List.of(TestUsers.CAMILLE_ID)),
          Map.entry("search", List.of(TestUsers.CAMILLE_ID, TestSearches.CAMILLE_SEARCH_ID)),
          Map.entry(
              "search-edit-form", List.of(TestUsers.CAMILLE_ID, TestSearches.CAMILLE_SEARCH_ID)),
          Map.entry("notifications", List.of(TestUsers.DOMINIQUE_ID)),
          Map.entry(
              "notification",
              List.of(
                  TestUsers.DOMINIQUE_ID,
                  TestNotifications.OF_DOMINIQUE.get(0).searchId(),
                  TestNotifications.OF_DOMINIQUE.get(0).listingId())),
          Map.entry("lots", List.of(TestUsers.CAMILLE_ID)),
          Map.entry("lot-create-form", List.of(TestUsers.CAMILLE_ID)),
          Map.entry("lot", List.of(TestLots.CAMILLE_OFFER_ID)),
          Map.entry("lot-item", List.of(TestLots.CAMILLE_OFFER_ID, TestListings.OLD_NEWEST_ID)),
          Map.entry("lot-edit-form", List.of(TestLots.CAMILLE_OFFER_ID)),
          Map.entry("user-conversations", List.of(TestUsers.CAMILLE_ID)),
          Map.entry("conversation", List.of(TestConversations.ABOUT_A_LISTING_ID)),
          Map.entry("messages", List.of(TestConversations.ABOUT_A_LISTING_ID)),
          Map.entry("message-create-form", List.of(TestConversations.ABOUT_A_LISTING_ID)),
          Map.entry(
              "message",
              List.of(TestConversations.ABOUT_A_LISTING_ID, TestConversations.FIRST_MESSAGE_ID)));

  /** The rows whose example values belong to another user than camille. */
  private static final Map<String, TestUsers.Account> EXAMPLE_OWNERS =
      Map.of("notifications", TestUsers.DOMINIQUE, "notification", TestUsers.DOMINIQUE);

  /**
   * Values that name no stored item of a row, for a method whose success has no content: its
   * request then changes no data that another test reads. The favourite names a published listing
   * that camille does not keep; the lot item names no listing.
   */
  private static final Map<String, List<String>> ABSENT_EXAMPLE_VALUES =
      Map.of(
          "favorite",
          List.of(TestUsers.CAMILLE_ID, TestListings.OLD_NEWEST_ID),
          "lot-item",
          List.of(TestLots.CAMILLE_OFFER_ID, TestListings.NO_SUCH_ID));

  /**
   * One row of the contract. The path is the URI template of the file, with no context path. The
   * read and write rules come from {@code auth}; {@code authenticatedTemplates} comes from {@code
   * templates: owner} or {@code templates: user}; {@code preconditionsRequired} from {@code
   * preconditions: required}.
   */
  public record Resource(
      String name,
      String template,
      List<HttpMethod> methods,
      List<MediaType> media,
      Map<HttpMethod, MediaType> consumes,
      String anonymousCache,
      String authenticatedCache,
      String htmlTag,
      String jsonTag,
      List<Integer> statuses,
      boolean publicRead,
      boolean ownerRead,
      boolean publicWrite,
      boolean ownerWrite,
      boolean authenticatedTemplates,
      boolean preconditionsRequired,
      boolean done) {

    public boolean isHtml(MediaType type) {
      return MediaType.TEXT_HTML.equalsTypeAndSubtype(type);
    }

    /**
     * HAL-FORMS of a row with {@code templates: owner} or {@code user} needs an authenticated user.
     */
    public boolean anonymousCanRead(MediaType type) {
      return publicRead
          && !(authenticatedTemplates && MediaTypes.HAL_FORMS_JSON.equalsTypeAndSubtype(type));
    }

    /** GET and HEAD follow the read rule of the row, the other methods its write rule. */
    public boolean anonymousCanUse(HttpMethod method) {
      return READS.contains(method) ? publicRead : publicWrite;
    }

    public boolean takesForm(HttpMethod method) {
      return MediaType.APPLICATION_FORM_URLENCODED.equalsTypeAndSubtype(consumes.get(method));
    }

    /**
     * The Atom feed takes the value of the HTML page, because the proxy may compress it. The proxy
     * may compress the stylesheet too, but no write needs its tag in If-Match, so it stays strong.
     */
    public String tagStrength(MediaType type) {
      return isHtml(type) || MediaType.APPLICATION_ATOM_XML.equalsTypeAndSubtype(type)
          ? htmlTag
          : jsonTag;
    }
  }

  /** One entry of {@code x-etag}: the tag strength of the HTML page and of the JSON family. */
  public record EtagProfile(String html, String json) {}

  private final String contextPath;
  private final List<Resource> resources;
  private final Map<String, EtagProfile> etagProfiles;
  private final List<String> exempt;
  private final AntPathMatcher matcher = new AntPathMatcher();

  @SuppressWarnings("unchecked")
  public Contract(String contextPath) {
    this.contextPath = contextPath;
    Map<String, Object> file;
    try (Reader reader = Files.newBufferedReader(FILE)) {
      LoaderOptions options = new LoaderOptions();
      options.setMaxAliasesForCollections(ALIAS_LIMIT);
      file = new Yaml(options).load(reader);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    this.exempt = (List<String>) file.get("exempt");
    Map<String, EtagProfile> profiles = new LinkedHashMap<>();
    ((Map<String, Map<String, String>>) file.get("x-etag"))
        .forEach((name, etag) ->
            profiles.put(name, new EtagProfile(etag.get("html"), etag.get("json"))));
    this.etagProfiles = Map.copyOf(profiles);
    this.resources =
        ((List<Map<String, Object>>) file.get("resources")).stream().map(Contract::row).toList();
  }

  @SuppressWarnings("unchecked")
  private static Resource row(Map<String, Object> row) {
    Map<String, String> cache = (Map<String, String>) row.get("cache");
    Map<String, String> etag = (Map<String, String>) row.get("etag");
    Map<HttpMethod, MediaType> consumes = new LinkedHashMap<>();
    ((Map<String, String>) row.getOrDefault("consumes", Map.of()))
        .forEach((method, type) -> {
          if (!type.equals(NO_BODY)) {
            consumes.put(HttpMethod.valueOf(method), MediaType.parseMediaType(type));
          }
        });
    Object auth = row.get("auth");
    Map<String, String> rules =
        auth instanceof Map<?, ?>
            ? (Map<String, String>) auth
            : Map.of("read", (String) auth, "write", (String) auth);
    return new Resource(
        (String) row.get("name"),
        (String) row.get("path"),
        ((List<String>) row.get("methods")).stream().map(HttpMethod::valueOf).toList(),
        ((List<String>) row.get("media")).stream().map(MediaType::parseMediaType).toList(),
        Map.copyOf(consumes),
        cache.get("anonymous"),
        cache.get("authenticated"),
        etag.get("html"),
        etag.get("json"),
        (List<Integer>) row.get("statuses"),
        rules.get("read").equals(PUBLIC),
        rules.get("read").equals(OWNER),
        rules.get("write").equals(PUBLIC),
        rules.get("write").equals(OWNER),
        AUTHENTICATED_TEMPLATES.contains(row.getOrDefault("templates", "")),
        REQUIRED.equals(row.get("preconditions")),
        row.get("status").equals("done"));
  }

  public List<Resource> all() {
    return resources;
  }

  /** Keyed by the name of the entry under {@code x-etag}, which a row names by its anchor. */
  public Map<String, EtagProfile> etagProfiles() {
    return etagProfiles;
  }

  public List<Resource> done() {
    return resources.stream().filter(Resource::done).toList();
  }

  /**
   * The done rows that a GET reads in this type; at least one, so that a sweep checks something.
   */
  public List<Resource> readableRowsWith(MediaType type) {
    List<Resource> rows =
        done().stream()
            .filter(row -> row.methods().contains(HttpMethod.GET))
            .filter(row -> row.media().contains(type))
            .toList();
    if (rows.isEmpty()) {
      throw new IllegalArgumentException("No done row with " + type);
    }
    return rows;
  }

  public Resource resource(String name) {
    return resources.stream().filter(row -> row.name().equals(name)).findFirst().orElseThrow();
  }

  /** The request path of a resource whose URI template has no path variable, with no query. */
  public String path(Resource resource) {
    String pattern = pathPattern(resource);
    if (pattern.contains("{")) {
      throw new IllegalArgumentException("The path has a variable: " + resource.template());
    }
    return local(pattern);
  }

  public String path(String name) {
    return path(resource(name));
  }

  /** The request path of a row, with one value for each variable of its template, in order. */
  public String path(String name, Object... values) {
    return new UriTemplate(local(pathPattern(resource(name)))).expand(values).getRawPath();
  }

  /** The request path of a row, with its example value for each variable of its template. */
  public String examplePath(Resource resource) {
    return path(resource.name(), EXAMPLE_VALUES.getOrDefault(resource.name(), List.of()).toArray());
  }

  /** The account that owns the example values of a row. */
  public TestUsers.Account exampleOwner(Resource resource) {
    return EXAMPLE_OWNERS.getOrDefault(resource.name(), TestUsers.CAMILLE);
  }

  /** The request path of a row, with its values that name no stored item. */
  public String absentExamplePath(Resource resource) {
    return path(resource.name(), ABSENT_EXAMPLE_VALUES.get(resource.name()).toArray());
  }

  /** The path part of a URI template: without the query expression. */
  public static String pathPattern(Resource resource) {
    int query = resource.template().indexOf("{?");
    return query < 0 ? resource.template() : resource.template().substring(0, query);
  }

  /**
   * The pattern of a mapping as the contract writes it: {@code {id:regex}} becomes {@code {id}}. A
   * regex can hold braces, such as {@code {8}}, so the depth of the braces is counted.
   */
  public static String withoutRegex(String pattern) {
    StringBuilder result = new StringBuilder();
    int depth = 0;
    boolean inRegex = false;
    for (char character : pattern.toCharArray()) {
      if (character == '{') {
        depth++;
      }
      if (depth == 1 && character == ':') {
        inRegex = true;
      }
      if (character == '}') {
        depth--;
        if (depth == 0) {
          inRegex = false;
        }
      }
      if (!inRegex) {
        result.append(character);
      }
    }
    return result.toString();
  }

  /**
   * The values of the template variables of a row in a request path. Empty when the path does not
   * fit the template.
   */
  public Map<String, String> variables(String name, String requestPath) {
    return new UriTemplate(local(pathPattern(resource(name)))).match(requestPath);
  }

  /** True when a request path, with no query, fits the URI template of a row. */
  public boolean fits(Resource resource, String requestPath) {
    return new UriTemplate(local(pathPattern(resource))).matches(requestPath);
  }

  /** The rows whose template a path fits; a template with no variable wins over the others. */
  public List<String> rowsOf(String requestPath) {
    List<Resource> fitting = resources.stream().filter(row -> fits(row, requestPath)).toList();
    List<Resource> exact = fitting.stream().filter(row -> !pathPattern(row).contains("{")).toList();
    return (exact.isEmpty() ? fitting : exact).stream().map(Resource::name).toList();
  }

  public boolean isExempt(String pattern) {
    return exempt.stream().anyMatch(rule -> matcher.match(rule, pattern));
  }

  public String health() {
    return local(HEALTH);
  }

  public String unknown() {
    return local(UNKNOWN);
  }

  /** The path that the server dispatches to when an error leaves Spring MVC. */
  public String serverError() {
    return local(SERVER_ERROR);
  }

  /** Puts the context path in front of a path of the application. */
  public String local(String path) {
    return UriComponentsBuilder.fromPath(contextPath).path(path).build().getPath();
  }

  /** True for the static files and the management endpoints: they are not negotiated. */
  public boolean isNotNegotiated(String requestPath) {
    return NOT_NEGOTIATED.stream().anyMatch(rule -> matcher.match(local(rule), requestPath));
  }
}
