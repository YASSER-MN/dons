package fr.uca.dons;

import static fr.uca.dons.support.Refusals.assertRefused;
import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.AllowHeader;
import fr.uca.dons.support.Contract;
import fr.uca.dons.support.Contract.Resource;
import fr.uca.dons.support.ContractHeader;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestApplication;
import fr.uca.dons.support.TestUsers;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

class ContractConformanceTest extends FunctionalTest {

  private static final List<HttpMethod> PROBES =
      List.of(HttpMethod.POST, HttpMethod.PUT, HttpMethod.PATCH, HttpMethod.DELETE);

  /** A media type that no resource of the application offers. */
  private static final String NOT_OFFERED = "application/x-not-offered";

  private static final String NOT_TAKEN = "application/x-not-taken";

  private static final String NO_TAG = "none";

  /**
   * The statuses of the header that a request can meet before the media type is checked: the
   * credentials, the CSRF token, the method. The 400 and 413 of a syntax error stay out, so that a
   * wrong answer to an unknown media type still fails.
   */
  private static final List<Integer> STATUSES_BEFORE_NEGOTIATION = List.of(401, 403, 405);

  private final RequestMappingHandlerMapping mappings;

  ContractConformanceTest(
      @Autowired @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping mappings) {
    this.mappings = mappings;
  }

  @Test
  @Req({"T-08", "H-07"})
  void everyDoneResourceAnswersAsWritten() {
    assertThat(readable()).isNotEmpty();
    for (Resource resource : readable()) {
      for (MediaType type : resource.media()) {
        for (HttpMethod method : Contract.READS) {
          Http.Response response =
              http.send(
                  method,
                  contract.examplePath(resource),
                  null,
                  withOwnerCredentials(
                      resource,
                      !resource.anonymousCanRead(type),
                      HttpHeaders.ACCEPT,
                      type.toString()));

          assertThat(response.code())
              .as("%s %s as %s", method, resource.name(), type)
              .isEqualTo(200);
          assertThat(response.contentType().equalsTypeAndSubtype(type)).isTrue();
          if (resource.tagStrength(type).equals(NO_TAG)) {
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
      for (MediaType type : resource.media().stream().filter(resource::anonymousCanRead).toList()) {
        Http.Response response =
            http.get(contract.examplePath(resource), HttpHeaders.ACCEPT, type.toString());

        assertThat(response.code()).as("%s as %s", resource.name(), type).isEqualTo(200);
        assertThat(response.header(HttpHeaders.CACHE_CONTROL)).isEqualTo(resource.anonymousCache());
      }
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {HttpHeaders.COOKIE, HttpHeaders.AUTHORIZATION})
  @Req("H-10")
  void returnsTheAuthenticatedCachePolicyWhenTheRequestCarriesACredential(String header) {
    for (Resource resource : readable()) {
      TestUsers.Account owner = contract.exampleOwner(resource);
      String credential =
          header.equals(HttpHeaders.COOKIE)
              ? TestUsers.authCookie(TestUsers.login(http, contract, owner))
              : owner.basic();
      for (MediaType type : resource.media()) {
        Http.Response response =
            http.get(
                contract.examplePath(resource),
                HttpHeaders.ACCEPT,
                type.toString(),
                header,
                credential);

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
          boolean asTheOwner = !resource.anonymousCanRead(type);
          Http.Response first =
              http.get(
                  contract.examplePath(resource),
                  withOwnerCredentials(resource, asTheOwner, HttpHeaders.ACCEPT, type.toString()));
          String tag = first.header(HttpHeaders.ETAG);
          Http.Response response =
              http.get(
                  contract.examplePath(resource),
                  withOwnerCredentials(
                      resource,
                      asTheOwner,
                      HttpHeaders.ACCEPT,
                      type.toString(),
                      HttpHeaders.IF_NONE_MATCH,
                      tag));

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
            http.get(
                contract.examplePath(resource),
                withOwnerCredentials(
                    resource, !resource.publicRead(), HttpHeaders.ACCEPT, NOT_OFFERED));

        assertThat(response.code()).as(resource.name()).isEqualTo(406);
        assertThat(response.headerValues(HttpHeaders.LINK)).hasSameSizeAs(resource.media());
      }
    }
  }

  /** RFC 9110, section 13.1.2: the condition `*` is false when a current representation exists. */
  @Test
  @Req("H-08")
  void returns304WhenIfNoneMatchIsAWildcard() {
    for (Resource resource : contract.done()) {
      if (!resource.statuses().contains(304)) {
        continue;
      }
      for (MediaType type : resource.media()) {
        assertWildcardGives304(resource, type, true);
        if (resource.anonymousCanRead(type)) {
          assertWildcardGives304(resource, type, false);
        }
      }
    }
  }

  private void assertWildcardGives304(Resource resource, MediaType type, boolean asTheOwner) {
    for (HttpMethod method : Contract.READS) {
      String path = contract.examplePath(resource);
      Http.Response ok =
          http.send(
              method,
              path,
              null,
              withOwnerCredentials(resource, asTheOwner, HttpHeaders.ACCEPT, type.toString()));
      Http.Response notModified =
          http.send(
              method,
              path,
              null,
              withOwnerCredentials(
                  resource,
                  asTheOwner,
                  HttpHeaders.ACCEPT,
                  type.toString(),
                  HttpHeaders.IF_NONE_MATCH,
                  "*"));

      String request = "%s %s as %s".formatted(method, resource.name(), type);
      assertThat(ok.code()).as(request).isEqualTo(200);
      assertThat(ok.headerValues(HttpHeaders.ETAG)).as(request).hasSize(1);
      assertThat(notModified.code()).as(request).isEqualTo(304);
      for (String name : List.of(HttpHeaders.ETAG, HttpHeaders.CACHE_CONTROL, HttpHeaders.VARY)) {
        assertThat(notModified.headerValues(name))
            .as("%s of %s", name, request)
            .isEqualTo(ok.headerValues(name));
      }
      assertThat(notModified.body()).as(request).isEmpty();
    }
  }

  /** RFC 9110, section 13.2.1: the server ignores a condition when the answer without it is 404. */
  @ParameterizedTest
  @ValueSource(strings = {MediaType.APPLICATION_JSON_VALUE, BROWSER_ACCEPT})
  @Req("H-11")
  void returns404WhenIfNoneMatchIsAWildcardAndResourceIsUnknown(String accept) {
    String unknown = contract.path("listing", UUID.randomUUID());

    Http.Response refused =
        http.get(unknown, HttpHeaders.ACCEPT, accept, HttpHeaders.IF_NONE_MATCH, "*");

    assertRefused(refused, accept, 404, "Non trouvé");
  }

  /**
   * Only a row that an anonymous client may read can refuse it HAL-FORMS by 406: a row with an
   * owner read answers 401 first.
   */
  @Test
  @Req({"H-05", "T-08"})
  void returns406ToAnAnonymousRequestForHalFormsWhenOnlyAnAuthenticatedUserHasTemplates() {
    List<Resource> authenticatedTemplates =
        readable().stream()
            .filter(Resource::publicRead)
            .filter(Resource::authenticatedTemplates)
            .toList();
    assertThat(authenticatedTemplates).isNotEmpty();
    for (Resource resource : authenticatedTemplates) {
      for (HttpMethod method : Contract.READS) {
        Http.Response response =
            http.send(
                method,
                contract.examplePath(resource),
                null,
                HttpHeaders.ACCEPT,
                MediaTypes.HAL_FORMS_JSON_VALUE);

        assertThat(response.code()).as("%s %s", method, resource.name()).isEqualTo(406);
        assertThat(response.headerValues(HttpHeaders.LINK))
            .as("alternates of %s %s", method, resource.name())
            .hasSize(resource.media().size() - 1)
            .noneMatch(link -> link.contains(MediaTypes.HAL_FORMS_JSON_VALUE));
        assertThat(response.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
            .isTrue();
        assertThat(response.body().isEmpty()).isEqualTo(method.equals(HttpMethod.HEAD));
      }
    }
  }

  @Test
  @Req("H-05")
  void returnsAStatusOfTheContractWhenNoHandlerGivesTheAcceptedType() {
    for (Resource resource : contract.done()) {
      for (HttpMethod method : resource.methods()) {
        if (succeedsWithoutContent(resource, method)) {
          continue;
        }
        MediaType contentType = resource.consumes().get(method);
        // An empty object and an empty form hold no field: they create nothing.
        Http.Response response =
            contentType == null
                ? http.send(
                    method,
                    contract.examplePath(resource),
                    null,
                    withOwnerCredentials(
                        resource,
                        !resource.anonymousCanUse(method),
                        HttpHeaders.ACCEPT,
                        NOT_OFFERED))
                : sendWithToken(
                    method,
                    resource,
                    MediaType.APPLICATION_JSON.equalsTypeAndSubtype(contentType) ? "{}" : "",
                    HttpHeaders.CONTENT_TYPE,
                    contentType.toString(),
                    HttpHeaders.ACCEPT,
                    NOT_OFFERED);

        List<Integer> allowed = new ArrayList<>(resource.statuses());
        allowed.addAll(STATUSES_BEFORE_NEGOTIATION);
        assertThat(response.code())
            .as("%s %s", method, resource.name())
            .isIn(allowed)
            .isGreaterThanOrEqualTo(300);
        if (response.code() >= 400) {
          assertThat(
                  response.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
              .as("problem document for %s %s", method, resource.name())
              .isTrue();
        }
      }
    }
  }

  /**
   * A 204 sends no representation, so Accept has nothing to select and 406 does not apply (RFC 9110
   * sections 12.5.1 and 15.5.7).
   */
  @Test
  @Req("H-05")
  void returns204WithNoContentWhenTheSuccessHasNoContentAndNoHandlerGivesTheAcceptedType() {
    List<Resource> withoutContent =
        contract.done().stream()
            .filter(resource ->
                resource.methods().stream()
                    .anyMatch(method -> succeedsWithoutContent(resource, method)))
            .toList();
    assertThat(withoutContent).isNotEmpty();
    for (Resource resource : withoutContent) {
      Http.Response response =
          http.send(
              HttpMethod.DELETE,
              contract.absentExamplePath(resource),
              null,
              withOwnerCredentials(resource, true, HttpHeaders.ACCEPT, NOT_OFFERED));

      assertThat(response.code()).as("DELETE %s", resource.name()).isEqualTo(204);
      assertThat(response.headerValues(HttpHeaders.CONTENT_TYPE))
          .as("Content-Type of DELETE %s", resource.name())
          .isEmpty();
      assertThat(response.body()).as("body of DELETE %s", resource.name()).isEmpty();
    }
  }

  /**
   * A DELETE answers 204 on success. A row that requires a precondition answers 428 first to a
   * request that sends none.
   */
  private static boolean succeedsWithoutContent(Resource resource, HttpMethod method) {
    return method.equals(HttpMethod.DELETE) && !resource.preconditionsRequired();
  }

  @Test
  @Req("H-06")
  void returns415WhenNoHandlerTakesTheContentType() {
    List<Resource> writes =
        contract.done().stream().filter(resource -> !resource.consumes().isEmpty()).toList();
    assertThat(writes).isNotEmpty();
    for (Resource resource : writes) {
      for (HttpMethod method : resource.consumes().keySet()) {
        Http.Response json =
            sendWithToken(
                method,
                resource,
                "{}",
                HttpHeaders.CONTENT_TYPE,
                NOT_TAKEN,
                HttpHeaders.ACCEPT,
                MediaType.APPLICATION_JSON_VALUE);
        Http.Response html =
            sendWithToken(
                method,
                resource,
                "{}",
                HttpHeaders.CONTENT_TYPE,
                NOT_TAKEN,
                HttpHeaders.ACCEPT,
                BROWSER_ACCEPT);

        assertThat(json.code()).as("%s %s for JSON", method, resource.name()).isEqualTo(415);
        assertThat(html.code()).as("%s %s for a browser", method, resource.name()).isEqualTo(415);
        assertBothFormats(resource, json, html, MediaType.TEXT_HTML);
      }
    }
  }

  @ParameterizedTest(name = "{0}: {1}")
  @MethodSource("malformedGets")
  @Req("H-13")
  void answersAMalformedGetBelow500InBothFormats(String row, MalformedGet malformed) {
    Resource resource = contract.resource(row);
    Http.Response json = sendMalformed(resource, malformed, MediaType.APPLICATION_JSON_VALUE);
    Http.Response html = sendMalformed(resource, malformed, BROWSER_ACCEPT);

    assertBothFormats(resource, json, html, malformed.browserError());
  }

  /** Each representation of a row with a tag keeps its tag when the same build starts again. */
  @Test
  @Req("H-08")
  void returnsTheSameTagAfterAContextRestart() {
    List<String> firstStart = tagsOfANewStart();
    List<String> secondStart = tagsOfANewStart();

    assertThat(firstStart).isNotEmpty().doesNotContainNull().doesNotHaveDuplicates();
    assertThat(secondStart).isEqualTo(firstStart);
  }

  @ParameterizedTest(name = "{0}: {1}")
  @MethodSource("malformedBodies")
  @Req("H-13")
  void answersAMalformedPostBodyBelow500InBothFormats(String row, MalformedBody malformed) {
    Resource resource = contract.resource(row);
    Http.Response json = sendMalformed(resource, malformed, MediaType.APPLICATION_JSON_VALUE);
    Http.Response html = sendMalformed(resource, malformed, BROWSER_ACCEPT);

    assertBothFormats(resource, json, html, MediaType.TEXT_HTML);
  }

  @ParameterizedTest(name = "{0}: {1}")
  @MethodSource("malformedFormBodies")
  @Req("H-13")
  void answersAMalformedFormBodyWithTheTokenInTheFieldBelow500InBothFormats(
      String row, MalformedFormBody malformed) {
    Resource resource = contract.resource(row);
    Http.Response json = sendMalformed(resource, malformed, MediaType.APPLICATION_JSON_VALUE);
    Http.Response html = sendMalformed(resource, malformed, BROWSER_ACCEPT);

    assertThat(json.code()).as("status for JSON").isEqualTo(400);
    assertThat(html.code()).as("status for a browser").isEqualTo(400);
    assertBothFormats(resource, json, html, MediaType.TEXT_HTML);
    assertThat(json.body())
        .contains("\"title\":\"Requête incorrecte\"")
        .doesNotContain("Exception");
    assertThat(html.body()).contains("<h1>Requête incorrecte</h1>").doesNotContain("Exception");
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
                contract.examplePath(resource),
                "{}",
                HttpHeaders.CONTENT_TYPE,
                MediaType.APPLICATION_JSON_VALUE);

        assertThat(response.code()).as("%s %s", probe, resource.name()).isEqualTo(405);
        assertThat(AllowHeader.of(response)).isEqualTo(AllowHeader.of(resource));
      }
    }
  }

  @Test
  @Req("H-04")
  void returnsTheSameAllowListOnOptions() {
    for (Resource resource : contract.done()) {
      Http.Response response = http.send(HttpMethod.OPTIONS, contract.examplePath(resource), null);

      assertThat(response.code()).as(resource.name()).isEqualTo(200);
      assertThat(AllowHeader.of(response)).isEqualTo(AllowHeader.of(resource));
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
            String pattern = Contract.withoutRegex(mapped);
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
   * A GET whose query or one header breaks its syntax. The browser error type is the type of an
   * error answer to the browser {@code Accept}.
   */
  record MalformedGet(
      String name, String query, String moreAccept, List<String> headers, MediaType browserError) {

    @Override
    public String toString() {
      return name;
    }
  }

  private static final List<MalformedGet> MALFORMED_GETS =
      List.of(
          new MalformedGet("query with a bad escape", "x=%zz", "", List.of(), MediaType.TEXT_HTML),
          new MalformedGet(
              "query with brackets and a bare equals sign",
              "a[0]=1&x=a=b",
              "",
              List.of(),
              MediaType.TEXT_HTML),
          // An Accept with more ranges than the server sorts states no preference (H-05).
          new MalformedGet(
              "Accept with 60 more ranges",
              null,
              ", */*".repeat(60),
              List.of(),
              MediaType.APPLICATION_PROBLEM_JSON),
          new MalformedGet(
              "auth cookie with a bad escape",
              null,
              "",
              List.of(HttpHeaders.COOKIE, Http.AUTH_COOKIE + "=%zz"),
              MediaType.TEXT_HTML),
          new MalformedGet(
              "Accept-Language with a bad weight",
              null,
              "",
              List.of(HttpHeaders.ACCEPT_LANGUAGE, "en;q=x"),
              MediaType.TEXT_HTML),
          new MalformedGet(
              "Basic with bad Base64",
              null,
              "",
              List.of(HttpHeaders.AUTHORIZATION, "Basic !!!"),
              MediaType.TEXT_HTML),
          new MalformedGet(
              "Basic with no token",
              null,
              "",
              List.of(HttpHeaders.AUTHORIZATION, "Basic"),
              MediaType.TEXT_HTML),
          new MalformedGet(
              "If-None-Match with no closing quote",
              null,
              "",
              List.of(HttpHeaders.IF_NONE_MATCH, "\"abc"),
              MediaType.TEXT_HTML));

  static Stream<Arguments> malformedGets() {
    return new Contract("")
        .done().stream()
            .filter(resource -> resource.methods().contains(HttpMethod.GET))
            .flatMap(
                resource -> MALFORMED_GETS.stream().map(get -> Arguments.of(resource.name(), get)));
  }

  private Http.Response sendMalformed(Resource resource, MalformedGet malformed, String accept) {
    List<String> headers = new ArrayList<>(malformed.headers());
    headers.addAll(List.of(HttpHeaders.ACCEPT, accept + malformed.moreAccept()));
    return http.sendRaw(
        HttpMethod.GET,
        contract.examplePath(resource),
        malformed.query(),
        null,
        headers.toArray(String[]::new));
  }

  private List<String> tagsOfANewStart() {
    try (ConfigurableApplicationContext context =
        TestApplication.start(
            "--spring.profiles.active=test", "--server.servlet.context-path=" + contextPath())) {
      Http restarted = TestApplication.http(context);
      List<String> tags = new ArrayList<>();
      for (Resource resource : readable()) {
        resource.media().stream()
            .filter(type -> !NO_TAG.equals(resource.tagStrength(type)))
            .forEach(type -> tags.add(tagOf(restarted, resource, type)));
      }
      return tags;
    }
  }

  /** Each start listens on another port. The forwarded host keeps the links and the tag equal. */
  private String tagOf(Http client, Resource resource, MediaType type) {
    return client
        .get(
            contract.examplePath(resource),
            withOwnerCredentials(
                resource,
                !resource.anonymousCanRead(type),
                HttpHeaders.ACCEPT,
                type.toString(),
                "X-Forwarded-Proto",
                "https",
                "X-Forwarded-Host",
                "dons.example"))
        .header(HttpHeaders.ETAG);
  }

  /** A POST body that breaks the syntax of its content type. */
  record MalformedBody(String name, byte[] body) {

    @Override
    public String toString() {
      return name;
    }
  }

  private static final List<MalformedBody> MALFORMED_BODIES =
      List.of(
          // C3 opens a two-byte UTF-8 sequence and 28 cannot continue it.
          new MalformedBody("invalid UTF-8", new byte[] {(byte) 0xC3, 0x28}),
          new MalformedBody("an array", "[]".getBytes(StandardCharsets.UTF_8)));

  /**
   * No form row: a form body binds no field from these bytes, so the owner's request could succeed
   * and write a row; {@link #malformedFormBodies()} breaks the syntax of a form body.
   */
  static Stream<Arguments> malformedBodies() {
    return new Contract("")
        .done().stream()
            .filter(resource -> resource.consumes().containsKey(HttpMethod.POST))
            .filter(resource -> !resource.takesForm(HttpMethod.POST))
            .flatMap(resource ->
                MALFORMED_BODIES.stream().map(body -> Arguments.of(resource.name(), body)));
  }

  private Http.Response sendMalformed(Resource resource, MalformedBody malformed, String accept) {
    TestUsers.OpenForm open = TestUsers.openLoginForm(http, contract);
    return http.sendRaw(
        HttpMethod.POST,
        contract.examplePath(resource),
        null,
        malformed.body(),
        withOwnerCredentials(
            resource,
            !resource.anonymousCanUse(HttpMethod.POST),
            HttpHeaders.CONTENT_TYPE,
            resource.consumes().get(HttpMethod.POST).toString(),
            HttpHeaders.ACCEPT,
            accept,
            HttpHeaders.COOKIE,
            open.cookie(),
            Http.CSRF_HEADER,
            open.token()));
  }

  /**
   * A form body that breaks its syntax, with the token in the field {@code _csrf} and no CSRF
   * header, as a browser sends it: the CSRF filter then reads the parameters before any handler.
   */
  record MalformedFormBody(String name, String beforeToken, String afterToken) {

    @Override
    public String toString() {
      return name;
    }
  }

  private static final List<MalformedFormBody> MALFORMED_FORM_BODIES =
      List.of(
          new MalformedFormBody("bad escape after the token", "", "&x=%ZZ"),
          // C3 opens a two-byte UTF-8 sequence and 28 cannot continue it.
          new MalformedFormBody("invalid UTF-8 before the token", "x=%C3%28&", ""));

  static Stream<Arguments> malformedFormBodies() {
    return new Contract("")
        .done().stream()
            .filter(resource -> resource.takesForm(HttpMethod.POST))
            .flatMap(resource ->
                MALFORMED_FORM_BODIES.stream().map(body -> Arguments.of(resource.name(), body)));
  }

  private Http.Response sendMalformed(
      Resource resource, MalformedFormBody malformed, String accept) {
    TestUsers.OpenForm open = TestUsers.openLoginForm(http, contract);
    return http.send(
        HttpMethod.POST,
        contract.examplePath(resource),
        malformed.beforeToken() + TestUsers.fields("_csrf", open.token()) + malformed.afterToken(),
        HttpHeaders.CONTENT_TYPE,
        MediaType.APPLICATION_FORM_URLENCODED_VALUE,
        HttpHeaders.ACCEPT,
        accept,
        HttpHeaders.COOKIE,
        open.cookie());
  }

  /**
   * The rule of an error for the two kinds of client (H-13): no 5xx, a status of the row or of the
   * header of resources.yaml, one status, each in its format. A 406 and the 303 that sends a
   * browser to the login page differ by nature.
   */
  private void assertBothFormats(
      Resource resource, Http.Response json, Http.Response html, MediaType browserError) {
    List<Integer> allowed = new ArrayList<>(resource.statuses());
    allowed.addAll(ContractHeader.STATUSES);
    assertThat(json.code()).as("status for JSON").isIn(allowed).isLessThan(500);
    assertThat(html.code()).as("status for a browser").isIn(allowed).isLessThan(500);
    boolean toTheLogin =
        html.code() == 303
            && URI.create(html.header(HttpHeaders.LOCATION))
                .getRawPath()
                .equals(contract.path("login"));
    if (json.code() != 406 && html.code() != 406 && !toTheLogin) {
      assertThat(html.code()).as("same status in both formats").isEqualTo(json.code());
    }
    if (json.code() >= 400) {
      assertThat(json.contentType().equalsTypeAndSubtype(MediaType.APPLICATION_PROBLEM_JSON))
          .as("problem document for %s, got %s", json.code(), json.contentType())
          .isTrue();
    }
    if (html.code() >= 400) {
      assertThat(html.contentType().equalsTypeAndSubtype(browserError))
          .as("%s for %s, got %s", browserError, html.code(), html.contentType())
          .isTrue();
    }
  }

  /**
   * Sends a write with the CSRF cookie and the masked token of a fresh login form, and with the
   * credentials that the row asks for, so that the answer comes from the handler and not from the
   * CSRF check or the authentication. The headers are name and value pairs.
   */
  private Http.Response sendWithToken(
      HttpMethod method, Resource resource, String body, String... headers) {
    TestUsers.OpenForm open = TestUsers.openLoginForm(http, contract);
    List<String> all =
        new ArrayList<>(List.of(HttpHeaders.COOKIE, open.cookie(), Http.CSRF_HEADER, open.token()));
    all.addAll(List.of(headers));
    return http.send(
        method,
        contract.examplePath(resource),
        body,
        withOwnerCredentials(
            resource, !resource.anonymousCanUse(method), all.toArray(String[]::new)));
  }

  private List<Resource> readable() {
    return contract.done().stream()
        .filter(resource -> resource.methods().containsAll(Contract.READS))
        .toList();
  }
}
