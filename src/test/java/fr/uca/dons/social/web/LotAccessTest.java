package fr.uca.dons.social.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Refusals;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestLots;
import fr.uca.dons.support.TestUsers;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class LotAccessTest extends FunctionalTest {

  /** The lots of the reader do not hold this one, so the answer has no link to them. */
  @Test
  void showsAnOfferToAnotherUser() {
    Http.Response offer =
        read(TestLots.CAMILLE_OFFER_ID, TestUsers.DOMINIQUE, MediaTypes.HAL_JSON_VALUE);

    assertThat(offer.code()).isEqualTo(200);
    assertThat(offer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(JsonPath.<String>read(offer.body(), "$.kind")).isEqualTo("offer");
    assertThat(JsonPath.<Map<String, Object>>read(offer.body(), "$._links"))
        .containsOnlyKeys("self", "author");
  }

  @Test
  void showsARequestToTheDonor() {
    Http.Response request =
        read(TestLots.DOMINIQUE_REQUEST_ID, TestUsers.CAMILLE, MediaTypes.HAL_JSON_VALUE);

    assertThat(request.code()).isEqualTo(200);
    assertThat(request.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("private, no-cache");
    assertThat(JsonPath.<String>read(request.body(), "$.kind")).isEqualTo("request");
    assertThat(JsonPath.<String>read(request.body(), "$._links.collection.href"))
        .isEqualTo(http.url(contract.path("lots", TestUsers.CAMILLE_ID)));
  }

  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req({"H-11", "H-12"})
  void returns404ForARequestThatAThirdUserReadsAsForAnUnknownLot(String accept) {
    TestUsers.Account stranger = TestUsers.register(http, contract, "stranger").account();

    Http.Response hidden = read(TestLots.DOMINIQUE_REQUEST_ID, stranger, accept);
    Http.Response unknown = read(TestUsers.CAMILLE_ID, stranger, accept);

    Refusals.assertRefused(hidden, accept, 404, "Non trouvé");
    Refusals.assertRefused(unknown, accept, 404, "Non trouvé");
    assertThat(hidden.body().replace(TestLots.DOMINIQUE_REQUEST_ID, TestUsers.CAMILLE_ID))
        .isEqualTo(unknown.body());
  }

  private Http.Response read(String lotId, TestUsers.Account reader, String accept) {
    return http.get(
        contract.path("lot", lotId),
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.AUTHORIZATION,
        reader.basic());
  }
}
