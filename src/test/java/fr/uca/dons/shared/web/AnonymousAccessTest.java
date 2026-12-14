package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Contract;
import fr.uca.dons.support.Contract.Resource;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestUsers;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.util.UriTemplate;

/**
 * The last rule of the security configuration permits every request, so that an unknown URL answers
 * 404 and an unsupported method 405. Each owned mapping therefore needs a rule of its own.
 */
class AnonymousAccessTest extends FunctionalTest {

  private static final List<HttpMethod> READS = List.of(HttpMethod.GET, HttpMethod.HEAD);

  private final RequestMappingHandlerMapping mappings;

  AnonymousAccessTest(
      @Autowired @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping mappings) {
    this.mappings = mappings;
  }

  @Test
  @Req("H-12")
  void returns401ToAnonymousRequestOfEachOwnedMapping() {
    Map<String, Set<String>> methodsByPattern = mappedMethods();
    SoftAssertions softly = new SoftAssertions();
    int probes = 0;
    for (Resource row : contract.all()) {
      for (String name : methodsByPattern.getOrDefault(Contract.pathPattern(row), Set.of())) {
        HttpMethod method = HttpMethod.valueOf(name);
        boolean isPublic = READS.contains(method) ? row.publicRead() : row.publicWrite();
        if (isPublic) {
          continue;
        }
        Http.Response response =
            http.send(
                method,
                pathOf(row),
                READS.contains(method) ? null : "{}",
                HttpHeaders.ACCEPT,
                MediaType.APPLICATION_JSON_VALUE,
                HttpHeaders.CONTENT_TYPE,
                MediaType.APPLICATION_JSON_VALUE);
        softly.assertThat(response.code()).as("%s %s", method, row.name()).isEqualTo(401);
        softly
            .assertThat(response.headerValues(HttpHeaders.WWW_AUTHENTICATE))
            .as("WWW-Authenticate of %s %s", method, row.name())
            .isNotEmpty();
        probes++;
      }
    }
    assertThat(probes).isPositive();
    softly.assertAll();
  }

  /** The methods of each mapped pattern, as the contract writes the pattern; GET serves HEAD. */
  private Map<String, Set<String>> mappedMethods() {
    Map<String, Set<String>> methods = new LinkedHashMap<>();
    mappings
        .getHandlerMethods()
        .forEach((mapping, handler) -> {
          for (String mapped : mapping.getPatternValues()) {
            Set<String> names =
                methods.computeIfAbsent(Contract.withoutRegex(mapped), pattern -> new TreeSet<>());
            mapping.getMethodsCondition().getMethods().forEach(method -> names.add(method.name()));
            if (names.contains(HttpMethod.GET.name())) {
              names.add(HttpMethod.HEAD.name());
            }
          }
        });
    return methods;
  }

  /** A path of the row with camille in each variable: the filter decides before any lookup. */
  private String pathOf(Resource row) {
    int variables = new UriTemplate(Contract.pathPattern(row)).getVariableNames().size();
    return contract.path(
        row.name(), Collections.nCopies(variables, TestUsers.CAMILLE_ID).toArray());
  }
}
