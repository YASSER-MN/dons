package fr.uca.dons;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Contract;
import fr.uca.dons.support.Contract.Resource;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import java.util.Arrays;
import java.util.List;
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

  @Autowired
  @Qualifier("requestMappingHandlerMapping")
  private RequestMappingHandlerMapping mappings;

  @Test
  @Req({"T-08", "H-07"})
  void everyDoneResourceAnswersAsWritten() {
    assertThat(contract.done()).isNotEmpty();
    for (Resource resource : contract.done()) {
      for (MediaType type : resource.media()) {
        for (HttpMethod method : resource.methods()) {
          Http.Response response =
              http.send(method, contract.path(resource), null, HttpHeaders.ACCEPT, type.toString());

          assertThat(response.code())
              .as("%s %s as %s", method, resource.name(), type)
              .isEqualTo(200);
          assertThat(response.contentType().equalsTypeAndSubtype(type)).isTrue();
          String tag = response.header(HttpHeaders.ETAG);
          assertThat(tag.startsWith("W/")).isEqualTo(resource.tagStrength(type).equals("weak"));
          assertThat(response.body().isEmpty()).isEqualTo(method.equals(HttpMethod.HEAD));
        }
      }
    }
  }

  @Test
  @Req("H-07")
  void returnsTheAnonymousCachePolicyWhenTheRequestCarriesNoCredentials() {
    for (Resource resource : contract.done()) {
      for (MediaType type : resource.media()) {
        Http.Response response =
            http.get(contract.path(resource), HttpHeaders.ACCEPT, type.toString());

        assertThat(response.code()).isEqualTo(200);
        assertThat(response.header(HttpHeaders.CACHE_CONTROL)).isEqualTo(resource.anonymousCache());
      }
    }
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "Cookie: dons-auth=not-a-valid-token",
        "Authorization: Basic bm9ib2R5Om5vdGhpbmc="
      })
  @Req("H-10")
  void returnsTheAuthenticatedCachePolicyWhenTheRequestCarriesACredential(String credential) {
    String[] header = credential.split(": ", 2);
    for (Resource resource : contract.done()) {
      for (MediaType type : resource.media()) {
        Http.Response response =
            http.get(
                contract.path(resource), HttpHeaders.ACCEPT, type.toString(), header[0], header[1]);

        assertThat(response.code()).isEqualTo(200);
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
          Http.Response first =
              http.get(contract.path(resource), HttpHeaders.ACCEPT, type.toString());
          String tag = first.header(HttpHeaders.ETAG);
          Http.Response response =
              http.get(
                  contract.path(resource),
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
      if (resource.statuses().contains(406)) {
        Http.Response response =
            http.get(contract.path(resource), HttpHeaders.ACCEPT, "application/x-not-offered");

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
                contract.path(resource),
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
      Http.Response response = http.send(HttpMethod.OPTIONS, contract.path(resource), null);

      assertThat(response.code()).isEqualTo(200);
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
          for (String pattern : mapping.getPatternValues()) {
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
