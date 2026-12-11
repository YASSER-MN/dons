package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Contract.Resource;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;

/**
 * {@code Accept-Query} names the query formats of a resource that takes the QUERY method. No
 * resource of the contract takes it, so no OPTIONS answer sends the field, not even an empty one.
 */
class AcceptQueryTest extends FunctionalTest {

  @Test
  void returnsNoAcceptQueryOnOptions() {
    for (Resource resource : contract.done()) {
      Http.Response response = http.send(HttpMethod.OPTIONS, contract.examplePath(resource), null);

      assertThat(response.code()).as(resource.name()).isEqualTo(200);
      assertThat(response.headerValues(HttpHeaders.ACCEPT_QUERY)).as(resource.name()).isEmpty();
      assertThat(response.body()).isEmpty();
    }
  }
}
