package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.util.UriComponentsBuilder;

class RootRepresentationTest extends FunctionalTest {

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"*/*", "image/avif,image/webp,*/*"})
  @Req("T-08")
  void returnsHalFormsWhenAcceptIsMissingOrWildcard(String accept) {
    Http.Response response =
        accept == null ? http.get(root()) : http.get(root(), HttpHeaders.ACCEPT, accept);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_FORMS_JSON)).isTrue();
    assertThat(selfLink(response)).isEqualTo(http.url(root()));
  }

  @ParameterizedTest
  @ValueSource(
      strings = {"application/hal+json", "application/json", "application/json, */*;q=0.5"})
  @Req("T-08")
  void returnsHalWhenAcceptIsJsonOrHal(String accept) {
    MediaType expected =
        accept.startsWith(MediaTypes.HAL_JSON_VALUE)
            ? MediaTypes.HAL_JSON
            : MediaType.APPLICATION_JSON;

    Http.Response response = http.get(root(), HttpHeaders.ACCEPT, accept);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(expected)).isTrue();
    assertThat(selfLink(response)).isEqualTo(http.url(root()));
    assertThat(JsonPath.<Map<String, Object>>read(response.body(), "$"))
        .doesNotContainKey("_templates");
  }

  @Test
  @Req("T-08")
  void returnsHalFormsWithSelfLinkWhenAcceptIsHalForms() {
    Http.Response response = http.get(root(), HttpHeaders.ACCEPT, MediaTypes.HAL_FORMS_JSON_VALUE);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_FORMS_JSON)).isTrue();
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(response.header(HttpHeaders.LINK))
        .contains("<" + http.url(root()) + ">", "rel=\"alternate\"", "type=\"text/html\"");
    assertThat(selfLink(response)).isEqualTo(http.url(root()));
  }

  @Test
  @Req({"T-08", "T-07"})
  void returnsHtmlWhenAcceptIsABrowserHeader() {
    Http.Response response = http.get(root(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.header(HttpHeaders.LINK))
        .contains(
            "<" + http.url(root()) + ">",
            "rel=\"alternate\"",
            "type=\"" + MediaTypes.HAL_FORMS_JSON_VALUE + "\"");
    assertThat(response.body())
        .contains("<html lang=\"fr\">")
        .containsOnlyOnce("<h1>")
        .contains(
            "<link rel=\"alternate\" type=\""
                + MediaTypes.HAL_FORMS_JSON_VALUE
                + "\" href=\""
                + http.url(root())
                + "\">")
        .doesNotContain("<script");
  }

  @Test
  @Req("H-05")
  void returns406WithLinkAlternatesWhenAcceptIsXml() {
    Http.Response response = http.get(root(), HttpHeaders.ACCEPT, MediaType.APPLICATION_XML_VALUE);

    assertThat(response.code()).isEqualTo(406);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertOneAlternateForEachRepresentation(response);
  }

  @Test
  @Req("H-05")
  void returns406WhenAcceptDoesNotParse() {
    Http.Response response = http.get(root(), HttpHeaders.ACCEPT, "foo");

    assertThat(response.code()).isEqualTo(406);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(JsonPath.<Integer>read(response.body(), "$.status")).isEqualTo(406);
    assertOneAlternateForEachRepresentation(response);
  }

  @Test
  @Req("T-08")
  void returnsHalFormsWhenAcceptRepeatsTheWildcardManyTimes() {
    Http.Response response =
        http.get(root(), HttpHeaders.ACCEPT, String.join(",", Collections.nCopies(40, "*/*")));

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaTypes.HAL_FORMS_JSON)).isTrue();
  }

  @Test
  @Req("H-05")
  void returns406WhenAcceptHoldsMoreRangesThanTheServerSorts() {
    Http.Response api =
        http.get(root(), HttpHeaders.ACCEPT, String.join(",", Collections.nCopies(60, "*/*")));
    Http.Response browser =
        http.get(
            root(),
            HttpHeaders.ACCEPT,
            String.join(",", Collections.nCopies(60, MediaType.TEXT_HTML_VALUE)));

    for (Http.Response response : List.of(api, browser)) {
      assertThat(response.code()).isEqualTo(406);
      assertThat(response.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
          .isTrue();
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {BROWSER_ACCEPT, "application/prs.hal-forms+json", "application/json"})
  @Req("H-07")
  void returnsHeadersOfGetAndNoBodyOnHead(String accept) {
    Http.Response get = http.get(root(), HttpHeaders.ACCEPT, accept);
    Http.Response head = http.head(root(), HttpHeaders.ACCEPT, accept);

    assertThat(head.code()).isEqualTo(200);
    assertThat(head.body()).isEmpty();
    for (String name :
        List.of(
            HttpHeaders.CONTENT_TYPE,
            HttpHeaders.ETAG,
            HttpHeaders.CACHE_CONTROL,
            HttpHeaders.CONTENT_LANGUAGE,
            HttpHeaders.LINK,
            HttpHeaders.VARY)) {
      assertThat(head.header(name)).as(name).isEqualTo(get.header(name));
    }
  }

  @Test
  @Req("H-07")
  void returnsVaryOnEveryResponse() {
    Http.Response ok = http.get(root());
    Http.Response notModified =
        http.get(root(), HttpHeaders.IF_NONE_MATCH, ok.header(HttpHeaders.ETAG));
    Http.Response forbidden =
        http.send(
            HttpMethod.POST,
            root(),
            "a=b",
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_FORM_URLENCODED_VALUE);
    Http.Response notFound = http.get(contract.unknown());
    Http.Response notAllowed = http.send(HttpMethod.DELETE, root(), null);
    Http.Response notAcceptable =
        http.get(root(), HttpHeaders.ACCEPT, MediaType.APPLICATION_XML_VALUE);

    assertThat(
            List.of(
                ok.code(),
                notModified.code(),
                forbidden.code(),
                notFound.code(),
                notAllowed.code(),
                notAcceptable.code()))
        .containsExactly(200, 304, 403, 404, 405, 406);
    for (Http.Response response :
        List.of(ok, notModified, forbidden, notFound, notAllowed, notAcceptable)) {
      assertThat(response.header(HttpHeaders.VARY)).isEqualTo(Http.VARY);
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {BROWSER_ACCEPT, "application/prs.hal-forms+json"})
  @Req("T-04")
  void setsNoCookieOnAnonymousGet(String accept) {
    Http.Response response = http.get(root(), HttpHeaders.ACCEPT, accept);

    assertThat(response.code()).isEqualTo(200);
    assertThat(response.headerValues(HttpHeaders.SET_COOKIE)).isEmpty();
  }

  @Test
  @Req("T-05")
  void returnsLinksWithThePublicSchemeAndHostBehindAProxy() {
    String publicUrl =
        UriComponentsBuilder.newInstance()
            .scheme("https")
            .host("dons.example")
            .path(root())
            .toUriString();

    Http.Response response =
        http.get(
            root(),
            HttpHeaders.ACCEPT,
            MediaTypes.HAL_JSON_VALUE,
            "X-Forwarded-Proto",
            "https",
            "X-Forwarded-Host",
            "dons.example");

    assertThat(response.code()).isEqualTo(200);
    assertThat(selfLink(response)).isEqualTo(publicUrl);
    assertThat(response.header(HttpHeaders.LINK)).contains("<" + publicUrl + ">");
  }

  private void assertOneAlternateForEachRepresentation(Http.Response response) {
    List<String> links = response.headerValues(HttpHeaders.LINK);
    List<MediaType> representations = contract.resource("root").media();
    assertThat(links).hasSameSizeAs(representations);
    for (MediaType type : representations) {
      assertThat(links)
          .anySatisfy(link ->
              assertThat(link)
                  .contains(
                      "<" + http.url(root()) + ">", "rel=\"alternate\"", "type=\"" + type + "\""));
    }
  }

  private String root() {
    return contract.path("root");
  }

  private static String selfLink(Http.Response response) {
    return JsonPath.read(response.body(), "$._links.self.href");
  }
}
