package fr.uca.dons;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Contract;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.GoldenFile;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.ResourceTable;
import fr.uca.dons.support.ResourceTable.AcceptedBody;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.condition.ConsumesRequestCondition;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

class ResourceAnnexTest extends FunctionalTest {

  private static final Path ANNEX = Path.of("docs", "report", "ressources.adoc");
  private static final Path GENERATED = Path.of("target", "report-table", "ressources.adoc");

  /** A DELETE body has no defined semantics (RFC 9110, section 9.3.5). */
  private static final Set<HttpMethod> WITH_BODY =
      Set.of(HttpMethod.POST, HttpMethod.PUT, HttpMethod.PATCH);

  private final RequestMappingHandlerMapping mappings;

  ResourceAnnexTest(
      @Autowired @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping mappings) {
    this.mappings = mappings;
  }

  @Test
  @Req("L-05")
  void annexMatchesTheContractAndTheRequestMappings() {
    Map<String, List<AcceptedBody>> bodies = acceptedBodies();

    GoldenFile.assertMatches(
        ANNEX,
        GENERATED,
        ResourceTable.of(
            contract.all(),
            resource -> bodies.getOrDefault(Contract.pathPattern(resource), List.of())));
  }

  @Test
  void declaresConsumesOnEveryHandlerThatReadsABody() {
    List<HandlerMethod> withoutConsumes = new ArrayList<>();
    mappings
        .getHandlerMethods()
        .forEach((mapping, handler) -> {
          if (readsABody(mapping, handler)
              && mapping.getConsumesCondition().getConsumableMediaTypes().isEmpty()) {
            withoutConsumes.add(handler);
          }
        });

    assertThat(withoutConsumes).isEmpty();
  }

  @Test
  void requestMappingsAcceptTheBodyTypesOfTheContract() {
    Map<String, Map<HttpMethod, Set<MediaType>>> mapped = new HashMap<>();
    acceptedBodies()
        .forEach((pattern, bodies) ->
            bodies.forEach(body ->
                mapped
                    .computeIfAbsent(pattern, key -> new HashMap<>())
                    .put(body.method(), body.types())));
    Map<String, Map<HttpMethod, Set<MediaType>>> declared = new HashMap<>();
    contract.all().stream()
        .filter(resource -> !resource.consumes().isEmpty())
        .forEach(resource -> {
          Map<HttpMethod, Set<MediaType>> types = new HashMap<>();
          resource.consumes().forEach((method, type) -> types.put(method, Set.of(type)));
          declared.put(Contract.pathPattern(resource), types);
        });

    assertThat(mapped).isEqualTo(declared);
  }

  private static boolean readsABody(RequestMappingInfo mapping, HandlerMethod handler) {
    return mapping.getMethodsCondition().getMethods().stream()
            .anyMatch(method -> WITH_BODY.contains(method.asHttpMethod()))
        || Arrays.stream(handler.getMethodParameters())
            .anyMatch(parameter -> parameter.hasParameterAnnotation(RequestBody.class));
  }

  /** The accepted body types of each mapped path, as the contract writes the path. */
  private Map<String, List<AcceptedBody>> acceptedBodies() {
    Map<String, List<AcceptedBody>> bodies = new HashMap<>();
    mappings
        .getHandlerMethods()
        .forEach((mapping, handler) -> {
          ConsumesRequestCondition consumes = mapping.getConsumesCondition();
          for (RequestMethod method : mapping.getMethodsCondition().getMethods()) {
            if (!WITH_BODY.contains(method.asHttpMethod())) {
              continue;
            }
            for (String pattern : mapping.getPatternValues()) {
              bodies
                  .computeIfAbsent(Contract.withoutRegex(pattern), key -> new ArrayList<>())
                  .add(
                      new AcceptedBody(
                          method.asHttpMethod(),
                          consumes.getConsumableMediaTypes(),
                          consumes.isBodyRequired()));
            }
          }
        });
    return bodies;
  }
}
