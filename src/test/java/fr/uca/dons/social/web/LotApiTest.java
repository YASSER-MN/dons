package fr.uca.dons.social.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.EntityTags;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Refusals;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestListings;
import fr.uca.dons.support.TestLots;
import fr.uca.dons.support.TestUsers;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.UriTemplate;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class LotApiTest extends FunctionalTest {

  @ParameterizedTest
  @ValueSource(strings = {MediaTypes.HAL_JSON_VALUE, MediaType.APPLICATION_JSON_VALUE})
  @Req("H-10")
  void returnsTheLotInTheAcceptedType(String accept) {
    Http.Response lot = read(accept);

    assertThat(lot.code()).isEqualTo(200);
    assertThat(lot.contentType().equalsTypeAndSubtype(MediaType.parseMediaType(accept))).isTrue();
    assertThat(lot.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(lot.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(lot.header(HttpHeaders.ETAG)).matches(EntityTags.STRONG);
    String url = http.url(contract.path("lot", TestLots.CAMILLE_OFFER_ID));
    assertThat(lot.headerValues(HttpHeaders.LINK))
        .singleElement()
        .satisfies(link ->
            assertThat(link).contains("<" + url + ">", "rel=\"alternate\"", "type=\"text/html\""));
    assertThat(JsonPath.<Map<String, Object>>read(lot.body(), "$"))
        .containsOnlyKeys("kind", "createdAt", "_links", "_embedded");
    assertThat(JsonPath.<String>read(lot.body(), "$._links.self.href")).isEqualTo(url);
    String camille = http.url(contract.path("user", TestUsers.CAMILLE_ID));
    assertThat(JsonPath.<String>read(lot.body(), "$._links.author.href")).isEqualTo(camille);
    assertThat(JsonPath.<String>read(lot.body(), "$._links['dons:donor'].href")).isEqualTo(camille);
    assertThat(JsonPath.<String>read(lot.body(), "$._links.collection.href"))
        .isEqualTo(http.url(contract.path("lots", TestUsers.CAMILLE_ID)));
    assertThat(JsonPath.<String>read(lot.body(), "$.kind")).isEqualTo("offer");
    assertThat(JsonPath.<String>read(lot.body(), "$.createdAt")).isEqualTo("2026-06-10T08:00:00Z");
    assertThat(JsonPath.<List<String>>read(lot.body(), "$._embedded.item[*]._links.self.href"))
        .containsExactlyInAnyOrder(
            http.url(itemOfTheOffer(TestListings.OLD_NEWEST_ID)),
            http.url(itemOfTheOffer(TestListings.OLD_SECOND_ID)));
    assertThat(JsonPath.<List<String>>read(lot.body(), "$._embedded.item[*]._links.related.href"))
        .containsExactlyInAnyOrder(
            http.url(contract.path("listing", TestListings.OLD_NEWEST_ID)),
            http.url(contract.path("listing", TestListings.OLD_SECOND_ID)));
  }

  /** The client expands the link with the id of a listing, then sends a PUT. */
  @Test
  void offersTheWritesToTheCreator() {
    Http.Response lot = read(MediaTypes.HAL_FORMS_JSON_VALUE);

    assertThat(lot.code()).isEqualTo(200);
    assertThat(lot.contentType().equalsTypeAndSubtype(MediaTypes.HAL_FORMS_JSON)).isTrue();
    assertThat(lot.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-cache");
    assertThat(lot.header(HttpHeaders.ETAG)).matches(EntityTags.STRONG);
    assertThat(JsonPath.<List<String>>read(lot.body(), "$._templates.*.method"))
        .containsExactly("DELETE");
    assertThat(JsonPath.<Map<String, Object>>read(lot.body(), "$._templates.default"))
        .doesNotContainKey("target");
    assertThat(JsonPath.<Boolean>read(lot.body(), "$._links['dons:lot-item'].templated")).isTrue();
    String template = JsonPath.read(lot.body(), "$._links['dons:lot-item'].href");
    assertThat(UriTemplate.of(template).expand(Map.of("listingId", TestListings.BICYCLE_ID)))
        .hasToString(http.url(itemOfTheOffer(TestListings.BICYCLE_ID)));
  }

  /** Without a template for this user, there is no HAL-FORMS to give. */
  @Test
  @Req("H-05")
  void returns406WhenAnotherUserAcceptsOnlyHalForms() {
    Http.Response refused =
        http.get(
            contract.path("lot", TestLots.CAMILLE_OFFER_ID),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_FORMS_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.DOMINIQUE.basic());

    Refusals.assertRefused(refused, MediaType.APPLICATION_JSON_VALUE, 406, "Non acceptable");
  }

  /** RFC 9110, section 15.4.5: a 304 carries the headers that a 200 would have sent. */
  @Test
  @Req("H-08")
  void returns304WithTheHeadersOfTheOkWhenTagIsCurrent() {
    Http.Response ok = read(MediaTypes.HAL_JSON_VALUE);

    Http.Response notModified =
        http.get(
            contract.path("lot", TestLots.CAMILLE_OFFER_ID),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            HttpHeaders.AUTHORIZATION,
            TestUsers.CAMILLE.basic(),
            HttpHeaders.IF_NONE_MATCH,
            ok.header(HttpHeaders.ETAG));

    assertThat(notModified.code()).isEqualTo(304);
    for (String name :
        List.of(
            HttpHeaders.ETAG,
            HttpHeaders.CACHE_CONTROL,
            HttpHeaders.CONTENT_LANGUAGE,
            HttpHeaders.LINK,
            HttpHeaders.VARY)) {
      assertThat(notModified.headerValues(name)).as(name).isEqualTo(ok.headerValues(name));
    }
    assertThat(notModified.headerValues(HttpHeaders.CACHE_CONTROL))
        .containsExactly("private, no-cache");
    assertThat(notModified.body()).isEmpty();
  }

  private String itemOfTheOffer(String listingId) {
    return contract.path("lot-item", TestLots.CAMILLE_OFFER_ID, listingId);
  }

  private Http.Response read(String accept) {
    return http.get(
        contract.path("lot", TestLots.CAMILLE_OFFER_ID),
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.AUTHORIZATION,
        TestUsers.CAMILLE.basic());
  }
}
