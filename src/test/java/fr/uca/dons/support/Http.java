package fr.uca.dons.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.client.EntityExchangeResult;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * The one HTTP entry of the functional tests. It checks the rules that hold for every response of
 * the suite.
 */
public final class Http {

  public static final String VARY = "Accept, Accept-Language, Cookie, Authorization";
  public static final String AUTH_COOKIE = "dons-auth";
  public static final String CSRF_COOKIE = "XSRF-TOKEN";

  /** A response with the body as text. An empty body is the empty string. */
  public record Response(HttpStatusCode status, HttpHeaders headers, String body) {

    public int code() {
      return status.value();
    }

    /** The value of a header that the response must hold exactly once. */
    public String header(String name) {
      assertThat(headers.get(name)).as("header %s", name).hasSize(1);
      return headers.getFirst(name);
    }

    public List<String> headerValues(String name) {
      return headers.getOrEmpty(name);
    }

    public MediaType contentType() {
      return MediaType.parseMediaType(header(HttpHeaders.CONTENT_TYPE));
    }
  }

  private final String baseUrl;
  private final Contract contract;
  private final RestTestClient client;

  public Http(int port, Contract contract) {
    this.baseUrl =
        UriComponentsBuilder.newInstance()
            .scheme("http")
            .host("localhost")
            .port(port)
            .toUriString();
    this.contract = contract;
    this.client = RestTestClient.bindToServer().baseUrl(baseUrl).build();
  }

  /** The absolute URL of a path, as a client of this server writes it. */
  public String url(String path) {
    return UriComponentsBuilder.fromUriString(baseUrl).path(path).toUriString();
  }

  /** Sends a GET. The headers are name and value pairs. */
  public Response get(String path, String... headers) {
    return send(HttpMethod.GET, path, null, headers);
  }

  public Response head(String path, String... headers) {
    return send(HttpMethod.HEAD, path, null, headers);
  }

  public Response send(HttpMethod method, String path, String body, String... headers) {
    var request = client.method(method).uri(path);
    for (int i = 0; i < headers.length; i += 2) {
      request.header(headers[i], headers[i + 1]);
    }
    if (body != null) {
      request.body(body.getBytes(StandardCharsets.UTF_8));
    }
    EntityExchangeResult<byte[]> result = request.exchange().returnResult(byte[].class);
    byte[] content = result.getResponseBody();
    Response response =
        new Response(
            result.getStatus(),
            result.getResponseHeaders(),
            content == null ? "" : new String(content, StandardCharsets.UTF_8));
    checkSuiteRules(path, result.getRequestHeaders(), response);
    return response;
  }

  private void checkSuiteRules(String path, HttpHeaders sent, Response response) {
    List<String> cookies = response.headerValues(HttpHeaders.SET_COOKIE);
    assertThat(cookies).as("no server-side session").noneMatch(c -> c.startsWith("JSESSIONID"));

    boolean isPublic =
        response.headerValues(HttpHeaders.CACHE_CONTROL).stream()
            .anyMatch(value -> value.contains("public"));
    boolean negotiated = !contract.isNotNegotiated(path);
    boolean credentials =
        sent.containsHeader(HttpHeaders.AUTHORIZATION)
            || sent.getOrEmpty(HttpHeaders.COOKIE).stream()
                .anyMatch(value -> value.contains(AUTH_COOKIE + "="));
    if (credentials && negotiated) {
      assertThat(isPublic).as("a response to a request with credentials is not public").isFalse();
    }
    if (!cookies.isEmpty()) {
      assertThat(isPublic).as("a response that sets a cookie is not public").isFalse();
    }
    if (negotiated) {
      assertThat(response.headerValues(HttpHeaders.VARY)).as("Vary").containsExactly(VARY);
    }
  }
}
