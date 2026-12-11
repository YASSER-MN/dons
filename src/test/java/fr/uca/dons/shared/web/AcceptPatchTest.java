package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Contract.Resource;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;

/**
 * {@code Accept-Patch} names the patch formats of a resource that takes PATCH (RFC 5789, section
 * 3.1). A resource with no PATCH sends no such field, not an empty one.
 */
class AcceptPatchTest extends FunctionalTest {

  @Test
  @Req("H-06")
  void returnsAcceptPatchOnOptionsOnlyForARowWithPatch() {
    assertThat(contract.done())
        .anyMatch(resource -> resource.consumes().containsKey(HttpMethod.PATCH));
    for (Resource resource : contract.done()) {
      Http.Response response = http.send(HttpMethod.OPTIONS, contract.examplePath(resource), null);

      assertThat(response.code()).as(resource.name()).isEqualTo(200);
      if (resource.consumes().containsKey(HttpMethod.PATCH)) {
        assertThat(response.headerValues(HttpHeaders.ACCEPT_PATCH))
            .as(resource.name())
            .containsExactly(resource.consumes().get(HttpMethod.PATCH).toString());
      } else {
        assertThat(response.headerValues(HttpHeaders.ACCEPT_PATCH)).as(resource.name()).isEmpty();
      }
      assertThat(response.body()).isEmpty();
    }
  }
}
