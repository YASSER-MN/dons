package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

@Import({
  FailingController.class,
  ServerErrorSource.class,
  FailingFilter.class,
  JsonOnlyController.class
})
class ErrorTest extends FunctionalTest {

  @Test
  @Req({"H-11", "H-13"})
  void returns404AsProblemJsonForAnApiClientAndAsHtmlForABrowser() {
    Http.Response api = http.get(contract.unknown());
    Http.Response browser = http.get(contract.unknown(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertProblem(api, 404, "Non trouvé");
    assertPage(browser, 404, "Non trouvé");
  }

  @Test
  @Req({"H-04", "H-13"})
  void returns405WithAllowAsProblemJsonAndAsHtml() {
    Http.Response api = http.send(HttpMethod.DELETE, contract.path("root"), null);
    Http.Response browser =
        http.send(
            HttpMethod.DELETE, contract.path("root"), null, HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertProblem(api, 405, "Méthode non autorisée");
    assertPage(browser, 405, "Méthode non autorisée");
    for (Http.Response response : List.of(api, browser)) {
      assertThat(Arrays.stream(response.header(HttpHeaders.ALLOW).split(",")).map(String::trim))
          .containsExactlyInAnyOrder("GET", "HEAD", "OPTIONS");
    }
  }

  @Test
  @Req({"H-05", "H-13"})
  void returns406AsProblemJson() {
    Http.Response api =
        http.get(contract.path("root"), HttpHeaders.ACCEPT, MediaType.APPLICATION_XML_VALUE);

    assertProblem(api, 406, "Non acceptable");
  }

  @Test
  @Req("H-05")
  void returns406AsHtmlWithOneLinkAlternateForEachRepresentation() {
    String path = contract.local(JsonOnlyController.PATH);

    Http.Response browser = http.get(path, HttpHeaders.ACCEPT, MediaType.TEXT_HTML_VALUE);

    assertPage(browser, 406, "Non acceptable");
    String target = "<" + http.url(path) + ">";
    assertThat(browser.headerValues(HttpHeaders.LINK))
        .containsExactlyInAnyOrder(
            target + ";rel=\"alternate\";type=\"application/hal+json\"",
            target + ";rel=\"alternate\";type=\"application/json\"");
  }

  @Test
  @Req("H-13")
  void returns500WithNoStackTraceAsProblemJsonAndAsHtml() {
    Http.Response api = http.get(contract.local(FailingController.PATH));
    Http.Response browser =
        http.get(contract.local(FailingController.PATH), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertProblem(api, 500, "Erreur interne du serveur");
    assertPage(browser, 500, "Erreur interne du serveur");
    for (Http.Response response : List.of(api, browser)) {
      assertThat(response.body())
          .doesNotContain(FailingController.SECRET, "Exception", "fr.uca.dons", "\tat ");
    }
  }

  @Test
  @Req({"H-07", "H-13"})
  void returnsOneCacheControlNoStoreWhenTheHandlerSetPublicCachingBeforeItFailed() {
    Http.Response api = http.get(contract.local(FailingController.PATH));
    Http.Response browser =
        http.get(contract.local(FailingController.PATH), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(api.code()).isEqualTo(500);
    assertThat(browser.code()).isEqualTo(500);
    assertThat(api.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
    assertThat(browser.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
  }

  @Test
  @Req({"H-13", "T-10"})
  void returnsTheErrorInEnglishWhenAcceptLanguageIsEnglish() {
    Http.Response api = http.get(contract.unknown(), HttpHeaders.ACCEPT_LANGUAGE, "en");
    Http.Response browser =
        http.get(
            contract.unknown(),
            HttpHeaders.ACCEPT,
            BROWSER_ACCEPT,
            HttpHeaders.ACCEPT_LANGUAGE,
            "en");

    assertThat(api.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("en");
    assertThat(JsonPath.<String>read(api.body(), "$.title")).isEqualTo("Not Found");
    assertThat(browser.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("en");
    assertThat(browser.body()).contains("<html lang=\"en\">", "<h1>Not Found</h1>");
  }

  @Test
  @Req("H-13")
  void returnsTheHtmlPageWhenAcceptHoldsManyWildcardRanges() {
    String accept =
        Stream.concat(
                Stream.of(MediaType.TEXT_HTML_VALUE),
                IntStream.rangeClosed(1, 17).mapToObj(i -> "*/*;q=0.0" + (10 + i)))
            .collect(Collectors.joining(", "));

    Http.Response browser = http.get(contract.unknown(), HttpHeaders.ACCEPT, accept);

    assertPage(browser, 404, "Non trouvé");
  }

  @Test
  @Req("H-13")
  void returnsTheHtmlErrorPageOnTheErrorPathOfTheServer() {
    Http.Response browser =
        http.get(contract.local(ServerErrorSource.PATH), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertPage(browser, 409, "Conflit");
    assertThat(browser.body()).doesNotContain(FailingController.SECRET);
  }

  @Test
  @Req("H-13")
  void returnsAProblemDocumentOnTheErrorPathOfTheServer() {
    Http.Response api = http.get(contract.local(ServerErrorSource.PATH));

    assertProblem(api, 409, "Conflit");
    assertThat(api.body()).doesNotContain(FailingController.SECRET);
  }

  @Test
  @Req("H-13")
  void returns500WithNoDetailOfTheExceptionWhenAFilterFails() {
    Http.Response api = http.get(contract.local(FailingFilter.PATH));
    Http.Response browser =
        http.get(contract.local(FailingFilter.PATH), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertProblem(api, 500, "Erreur interne du serveur");
    assertPage(browser, 500, "Erreur interne du serveur");
    for (Http.Response response : List.of(api, browser)) {
      assertThat(response.body())
          .doesNotContain(FailingController.SECRET, "Exception", "fr.uca.dons", "\tat ");
    }
  }

  @Test
  @Req({"H-11", "H-13"})
  void returns404WhenAClientAsksForTheErrorPathOfTheServer() {
    Http.Response api = http.get(contract.serverError());
    Http.Response browser = http.get(contract.serverError(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertProblem(api, 404, "Non trouvé");
    assertPage(browser, 404, "Non trouvé");
  }

  @Test
  @Req("H-13")
  void permitsTheErrorDispatchOfAWriteWithNoCredentials() {
    Http.Response api =
        http.send(
            HttpMethod.POST,
            contract.local(ServerErrorSource.PATH),
            "{}",
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE);

    assertProblem(api, 409, "Conflit");
  }

  private static void assertProblem(Http.Response response, int status, String title) {
    assertThat(response.code()).isEqualTo(status);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
        .isTrue();
    assertThat(response.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(JsonPath.<Integer>read(response.body(), "$.status")).isEqualTo(status);
    assertThat(JsonPath.<String>read(response.body(), "$.title")).isEqualTo(title);
  }

  private static void assertPage(Http.Response response, int status, String title) {
    assertThat(response.code()).isEqualTo(status);
    assertThat(response.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(response.header(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
    assertThat(response.header(HttpHeaders.CONTENT_LANGUAGE)).isEqualTo("fr");
    assertThat(response.body())
        .contains("<html lang=\"fr\">", "<h1>" + title + "</h1>")
        .doesNotContain("<script");
  }
}
