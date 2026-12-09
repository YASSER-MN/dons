package fr.uca.dons;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Contract;
import fr.uca.dons.support.Contract.Resource;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestUsers;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

class ContractConformanceTest extends FunctionalTest {

  private static final List<HttpMethod> PROBES =
      List.of(HttpMethod.POST, HttpMethod.PUT, HttpMethod.PATCH, HttpMethod.DELETE);

  private static final List<HttpMethod> READS = List.of(HttpMethod.GET, HttpMethod.HEAD);

  /**
   * One value for each path variable of a row: the fixture user camille, a relation and a problem
   * type that the application documents.
   */
  private static final Map<String, List<String>> PATH_VALUES =
      Map.of(
          "user", List.of(TestUsers.CAMILLE_ID),
          "relation", List.of("me"),
          "problem", List.of("validation"));

  @Autowired
  @Qualifier("requestMappingHandlerMapping")
  private RequestMappingHandlerMapping mappings;

  @Test
  @Req({"T-08", "H-07"})
  void everyDoneResourceAnswersAsWritten() {
    assertThat(readable()).isNotEmpty();
    for (Resource resource : readable()) {
      for (MediaType type : resource.media()) {
        for (HttpMethod method : READS) {
          Http.Response response =
              http.send(method, pathOf(resource), null, HttpHeaders.ACCEPT, type.toString());

          assertThat(response.code())
              .as("%s %s as %s", method, resource.name(), type)
              .isEqualTo(200);
          assertThat(response.contentType().equalsTypeAndSubtype(type)).isTrue();
          if (resource.tagStrength(type).equals("none")) {
            assertThat(response.headerValues(HttpHeaders.ETAG))
                .as("ETag of %s as %s", resource.name(), type)
                .isEmpty();
          } else {
            assertThat(response.header(HttpHeaders.ETAG).startsWith("W/"))
                .isEqualTo(resource.tagStrength(type).equals("weak"));
          }
          assertThat(response.body().isEmpty()).isEqualTo(method.equals(HttpMethod.HEAD));
        }
      }
    }
  }

  @Test
  @Req("H-07")
  void returnsTheAnonymousCachePolicyWhenTheRequestCarriesNoCredentials() {
    for (Resource resource : readable()) {
      for (MediaType type : resource.media()) {
        Http.Response response = http.get(pathOf(resource), HttpHeaders.ACCEPT, type.toString());

        assertThat(response.code()).as("%s as %s", resource.name(), type).isEqualTo(200);
        assertThat(response.header(HttpHeaders.CACHE_CONTROL)).isEqualTo(resource.anonymousCache());
      }
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {HttpHeaders.COOKIE, HttpHeaders.AUTHORIZATION})
  @Req("H-10")
  void returnsTheAuthenticatedCachePolicyWhenTheRequestCarriesACredential(String header) {
    String credential =
        header.equals(HttpHeaders.COOKIE)
            ? TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE))
            : TestUsers.CAMILLE.basic();
    for (Resource resource : readable()) {
      for (MediaType type : resource.media()) {
        Http.Response response =
            http.get(pathOf(resource), HttpHeaders.ACCEPT, type.toString(), header, credential);

        assertThat(response.code()).as("%s as %s", resource.name(), type).isEqualTo(200);
        assertThat(response.header(HttpHeaders.CACHE_CONTROL))
            .isEqualTo(resource.authenticatedCache());
      }
    }
  }

  @Test
  @Req({"H-08", "H-05"})
  void returns304And406WhenTheRowListsThem() {
    for (Resource resource : contract.done()) {
      if (resource.statuses().contains(304)) {
        for (MediaType type : resource.media()) {
          Http.Response first = http.get(pathOf(resource), HttpHeaders.ACCEPT, type.toString());
          String tag = first.header(HttpHeaders.ETAG);
          Http.Response response =
              http.get(
                  pathOf(resource),
                  HttpHeaders.ACCEPT,
                  type.toString(),
                  HttpHeaders.IF_NONE_MATCH,
                  tag);

          assertThat(response.code()).as("%s as %s", resource.name(), type).isEqualTo(304);
          assertThat(response.header(HttpHeaders.ETAG)).isEqualTo(tag);
          assertThat(response.header(HttpHeaders.CACHE_CONTROL))
              .isEqualTo(first.header(HttpHeaders.CACHE_CONTROL));
          assertThat(response.body()).isEmpty();
        }
      }
      // A row with no GET proves its 406 in its own test: the probe here is a GET.
      if (resource.statuses().contains(406) && resource.methods().contains(HttpMethod.GET)) {
        Http.Response response =
            http.get(pathOf(resource), HttpHeaders.ACCEPT, "application/x-not-offered");

        assertThat(response.code()).as(resource.name()).isEqualTo(406);
        assertThat(response.headerValues(HttpHeaders.LINK)).hasSameSizeAs(resource.media());
      }
    }
  }

  @Test
  @Req("H-04")
  void returns405WithTheContractMethodsAndOptionsInAllow() {
    for (Resource resource : contract.done()) {
      for (HttpMethod probe : PROBES) {
        if (resource.methods().contains(probe)) {
          continue;
        }
        Http.Response response =
            http.send(
                probe,
                pathOf(resource),
                "{}",
                HttpHeaders.CONTENT_TYPE,
                MediaType.APPLICATION_JSON_VALUE);

        assertThat(response.code()).as("%s %s", probe, resource.name()).isEqualTo(405);
        assertThat(allowed(response)).isEqualTo(methodsAndOptions(resource));
      }
    }
  }

  @Test
  @Req("H-04")
  void returnsTheSameAllowListOnOptions() {
    for (Resource resource : contract.done()) {
      Http.Response response = http.send(HttpMethod.OPTIONS, pathOf(resource), null);

      assertThat(response.code()).as(resource.name()).isEqualTo(200);
      assertThat(allowed(response)).isEqualTo(methodsAndOptions(resource));
      assertThat(response.body()).isEmpty();
    }
  }

  @Test
  @Req("T-08")
  void everyHandlerMappingHasAContractRow() {
    assertThat(mappings.getHandlerMethods()).isNotEmpty();
    mappings
        .getHandlerMethods()
        .forEach((mapping, handler) -> {
          for (String mapped : mapping.getPatternValues()) {
            String pattern = withoutRegex(mapped);
            if (contract.isExempt(pattern)) {
              continue;
            }
            List<Resource> rows =
                contract.all().stream()
                    .filter(row -> Contract.pathPattern(row).equals(pattern))
                    .toList();
            assertThat(rows).as("contract row of %s (%s)", pattern, handler).hasSize(1);
            assertThat(rows.get(0).methods().stream().map(HttpMethod::name))
                .as("methods of %s", pattern)
                .containsAll(
                    mapping.getMethodsCondition().getMethods().stream().map(Enum::name).toList());
          }
        });
  }

  /**
   * The pattern of a mapping as the contract writes it: {@code {id:regex}} becomes {@code {id}}. A
   * regex can hold braces, such as {@code {8}}, so the depth of the braces is counted.
   */
  private static String withoutRegex(String pattern) {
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

  private List<Resource> readable() {
    return contract.done().stream()
        .filter(resource -> resource.methods().containsAll(READS))
        .toList();
  }

  private String pathOf(Resource resource) {
    return contract.path(
        resource.name(), PATH_VALUES.getOrDefault(resource.name(), List.of()).toArray());
  }

  private static TreeSet<String> allowed(Http.Response response) {
    TreeSet<String> methods = new TreeSet<>();
    for (String value : response.headerValues(HttpHeaders.ALLOW)) {
      Arrays.stream(value.split(",")).map(String::trim).forEach(methods::add);
    }
    return methods;
  }

  private static TreeSet<String> methodsAndOptions(Resource resource) {
    TreeSet<String> methods = new TreeSet<>();
    resource.methods().forEach(method -> methods.add(method.name()));
    methods.add(HttpMethod.OPTIONS.name());
    return methods;
  }
}
