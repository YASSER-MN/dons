package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.Contract;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.Stylesheet;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestUsers;
import java.net.URI;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.UriTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.util.HtmlUtils;

class CrawlTest extends FunctionalTest {

  /** More links than the fixtures hold: links that never repeat end the crawl. */
  private static final int MAX_LINKS = 1000;

  /** The target of an anchor, of a link element or of a form, as Mustache escapes it. */
  private static final Pattern HTML_TARGET = Pattern.compile("(?:href|action)=\"([^\"]*)\"");

  private static final Pattern FILE_EXTENSION = Pattern.compile(".*\\.[A-Za-z0-9]+");

  /** Segments that name an action, which the method of a request names instead (H-14). */
  private static final Set<String> VERBS =
      Set.of(
          "add", "create", "delete", "do", "edit", "find", "get", "list", "publish", "remove",
          "save", "search", "set", "show", "submit", "update");

  /** Segments that name a technology of the server (H-14). */
  private static final Set<String> TECHNOLOGIES =
      Set.of("api", "asp", "cgi", "hal", "html", "java", "json", "jsp", "php", "servlet", "xml");

  /** A template that the crawl submits with this body gets a problem document and its type. */
  private static final String EMPTY_BODY = "{}";

  private static final Set<Integer> LEADS_SOMEWHERE =
      Set.of(HttpStatus.UNAUTHORIZED.value(), HttpStatus.NOT_ACCEPTABLE.value());

  /** An HTML page that a crawl read, with the targets of its links and forms. */
  private record Page(URI address, List<URI> links) {}

  /**
   * The links that a crawl found and followed, the targets of templates and the templated links
   * that it found and did not follow, the HTML pages that it read, and each fetched link that led
   * nowhere.
   */
  private record Crawl(
      Set<URI> reached, Set<URI> unfollowed, List<Page> pages, List<String> failures) {

    Crawl(Set<URI> reached) {
      this(reached, new LinkedHashSet<>(), new ArrayList<>(), new ArrayList<>());
    }
  }

  @Test
  @Req({"T-09", "H-15"})
  void reachesEveryDoneResourceFromTheRoot() {
    Crawl crawl = crawlAsAnonymousAndAsOwners();
    List<String> paths = paths(crawl);

    assertThat(crawl.failures()).as("links that lead nowhere").isEmpty();
    assertThat(paths).allSatisfy(path -> assertThat(contract.rowsOf(path)).as(path).isNotEmpty());
    assertThat(
            paths(crawl.reached().stream()).stream()
                .flatMap(path -> contract.rowsOf(path).stream()))
        .as("rows reached through followed links")
        .containsAll(contract.done().stream().map(Contract.Resource::name).toList());
  }

  @Test
  @Req("H-14")
  void givesEveryReachedResourceAnOpaquePath() {
    assertThat(paths(crawlAsAnonymousAndAsOwners())).allSatisfy(CrawlTest::assertOpaque);
  }

  @Test
  @Req("T-09")
  void everyPageLeadsToTheRoot() {
    URI root = URI.create(http.url(contract.path("root")));

    assertThat(crawlAsAnonymousAndAsOwners().pages())
        .isNotEmpty()
        .allSatisfy(page -> assertThat(page.links()).as(page.address().toString()).contains(root));
  }

  /**
   * Only the anonymous crawl submits templates: an empty body changes nothing. Each owner reaches
   * the fixture rows of their own ({@link fr.uca.dons.support.TestNotifications}).
   */
  private Crawl crawlAsAnonymousAndAsOwners() {
    List<Crawl> crawls =
        List.of(
            crawl(this::refusedSubmission),
            crawl(target -> List.of(), HttpHeaders.AUTHORIZATION, TestUsers.CAMILLE.basic()),
            crawl(target -> List.of(), HttpHeaders.AUTHORIZATION, TestUsers.DOMINIQUE.basic()));
    Crawl all = new Crawl(new LinkedHashSet<>());
    for (Crawl crawl : crawls) {
      all.reached().addAll(crawl.reached());
      all.unfollowed().addAll(crawl.unfollowed());
      all.pages().addAll(crawl.pages());
      all.failures().addAll(crawl.failures());
    }
    return all;
  }

  /**
   * Follows every link from the root, as HTML and as HAL. The submission of a POST template gives
   * its target and the links that its answer leads to, or nothing when the crawl does not submit.
   */
  private Crawl crawl(Function<URI, List<URI>> submission, String... credentials) {
    URI root = URI.create(http.url(contract.path("root")));
    Deque<URI> queue = new ArrayDeque<>(List.of(root));
    Crawl crawl = new Crawl(new LinkedHashSet<>(queue));
    while (!queue.isEmpty()) {
      URI page = queue.remove();
      if (isReadable(page)) {
        fetch(page, submission, credentials, crawl).stream()
            .filter(crawl.reached()::add)
            .forEach(queue::add);
      }
      assertThat(crawl.reached()).as("links of the crawl").hasSizeLessThan(MAX_LINKS);
    }
    return crawl;
  }

  /**
   * A link leads somewhere when it answers 2xx or 3xx, 401 to an anonymous client, which then sends
   * credentials (RFC 9110, section 15.5.2), or 406 to the format that its row does not list.
   */
  private List<URI> fetch(
      URI page, Function<URI, List<URI>> submission, String[] credentials, Crawl crawl) {
    List<URI> links = new ArrayList<>();
    for (String accept : List.of(BROWSER_ACCEPT, API_ACCEPT)) {
      Http.Response answer = http.get(page, with(credentials, HttpHeaders.ACCEPT, accept));
      if (answer.status().isError() && !LEADS_SOMEWHERE.contains(answer.status().value())) {
        crawl.failures().add(answer.status().value() + " " + accept + " " + page);
      }
      links.addAll(links(page, answer, submission, crawl));
    }
    return links;
  }

  private List<URI> links(
      URI page, Http.Response answer, Function<URI, List<URI>> submission, Crawl crawl) {
    if (answer.status().is3xxRedirection()) {
      return List.of(page.resolve(answer.header(HttpHeaders.LOCATION)));
    }
    if (!answer.status().is2xxSuccessful()) {
      return List.of();
    }
    if (answer.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)) {
      List<URI> links = htmlLinks(page, answer.body());
      crawl.pages().add(new Page(page, links));
      return links;
    }
    // The stylesheet holds no link: StylesheetTest refuses url().
    if (answer.contentType().equalsTypeAndSubtype(Stylesheet.MEDIA_TYPE)) {
      return List.of();
    }
    List<URI> links = halLinks(page, answer.body(), crawl);
    links.addAll(templateTargets(page, answer.body(), submission, crawl));
    return links;
  }

  private static List<URI> htmlLinks(URI page, String body) {
    List<URI> links = new ArrayList<>();
    Matcher target = HTML_TARGET.matcher(body);
    while (target.find()) {
      links.add(page.resolve(HtmlUtils.htmlUnescape(target.group(1))));
    }
    return links;
  }

  /**
   * A curie is expanded with each relation of its prefix, the items of a lot with the id of a
   * listing, another template with no value. The item of that listing exists only after a PUT: it
   * is found, not followed.
   */
  private static List<URI> halLinks(URI page, String body, Crawl crawl) {
    List<String> relations =
        JsonPath.<List<Map<String, Object>>>read(body, "$.._links").stream()
            .flatMap(links -> links.keySet().stream())
            .filter(relation -> relation.contains(":"))
            .map(relation -> relation.substring(relation.indexOf(':') + 1))
            .toList();
    List<URI> links = new ArrayList<>();
    for (String href : JsonPath.<List<String>>read(body, "$.._links..href")) {
      UriTemplate template = UriTemplate.of(href);
      if (template.getVariableNames().contains("rel")) {
        relations.forEach(relation -> links.add(template.expand(Map.of("rel", relation))));
      } else if (template.getVariableNames().contains("listingId")) {
        crawl.unfollowed().add(template.expand(Map.of("listingId", TestListings.NO_SUCH_ID)));
      } else {
        links.add(page.resolve(Link.of(href).expand().getHref()));
      }
    }
    return links;
  }

  /**
   * A template target is a resource for its method only: the favourite template of a listing
   * targets a pair that a GET answers with 404 until the PUT creates it. A GET target is followed,
   * and a POST target is reached when the crawl submits it; any other target is found, not
   * followed, and does not count for the coverage of the done rows.
   */
  private static List<URI> templateTargets(
      URI page, String body, Function<URI, List<URI>> submission, Crawl crawl) {
    List<URI> targets = new ArrayList<>();
    for (Map<String, Object> form :
        JsonPath.<List<Map<String, Object>>>read(body, "$.._templates.*")) {
      if (form.get("target") instanceof String target) {
        URI resolved = page.resolve(target);
        List<URI> submitted =
            "POST".equals(form.get("method")) ? submission.apply(resolved) : List.of();
        if ("GET".equals(form.get("method"))) {
          targets.add(resolved);
        } else if (submitted.isEmpty()) {
          crawl.unfollowed().add(resolved);
        } else {
          targets.addAll(submitted);
        }
      }
    }
    return targets;
  }

  /**
   * The target is reached only when it refuses the empty body with a problem document; the type of
   * that document is a URI that a client can dereference (RFC 9457, 3.1.1).
   */
  private List<URI> refusedSubmission(URI target) {
    Http.Response refused =
        http.send(
            HttpMethod.POST,
            target.toString(),
            EMPTY_BODY,
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE,
            HttpHeaders.ACCEPT,
            MediaType.APPLICATION_JSON_VALUE);
    assertThat(refused.status().is4xxClientError()).as("an empty body to " + target).isTrue();
    assertThat(refused.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .as("the refusal of " + target)
        .isTrue();
    Map<String, Object> problem = JsonPath.read(refused.body(), "$");
    return problem.get("type") instanceof String type
        ? List.of(target, target.resolve(type))
        : List.of(target);
  }

  /** The paths of the followed links and of the template targets that were not followed. */
  private List<String> paths(Crawl crawl) {
    return paths(Stream.concat(crawl.reached().stream(), crawl.unfollowed().stream()));
  }

  private List<String> paths(Stream<URI> links) {
    return links
        .filter(this::isOfTheApplication)
        .map(URI::getRawPath)
        .filter(path -> !contract.isNotNegotiated(path))
        .distinct()
        .toList();
  }

  private boolean isReadable(URI link) {
    return isOfTheApplication(link)
        && !contract.isNotNegotiated(link.getRawPath())
        && contract.rowsOf(link.getRawPath()).stream()
            .anyMatch(name -> contract.resource(name).methods().contains(HttpMethod.GET));
  }

  private boolean isOfTheApplication(URI link) {
    return URI.create(http.url(contract.path("root"))).getAuthority().equals(link.getAuthority());
  }

  private static void assertOpaque(String path) {
    assertThat(path).as("filters go in the query").doesNotContain("=", ";");
    assertThat(Arrays.stream(path.split("/")))
        .as(path)
        .noneMatch(segment -> FILE_EXTENSION.matcher(segment).matches())
        .noneMatch(VERBS::contains)
        .noneMatch(TECHNOLOGIES::contains);
  }

  private static String[] with(String[] credentials, String... headers) {
    String[] all = Arrays.copyOf(credentials, credentials.length + headers.length);
    System.arraycopy(headers, 0, all, credentials.length, headers.length);
    return all;
  }
}
