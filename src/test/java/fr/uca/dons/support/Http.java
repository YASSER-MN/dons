package fr.uca.dons.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.Socket;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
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

  /** The header that carries the masked token of a form, for a request that is not a form. */
  public static final String CSRF_HEADER = "X-XSRF-TOKEN";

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

    /** The whole Set-Cookie value of a cookie that the response must set exactly once. */
    public String setCookie(String name) {
      List<String> cookies =
          headerValues(HttpHeaders.SET_COOKIE).stream()
              .filter(cookie -> cookie.startsWith(name + "="))
              .toList();
      assertThat(cookies).as("cookie %s", name).hasSize(1);
      return cookies.get(0);
    }

    public MediaType contentType() {
      return MediaType.parseMediaType(header(HttpHeaders.CONTENT_TYPE));
    }
  }

  private static final byte[] LINE_END = {'\r', '\n'};
  private static final byte[] HEAD_END = {'\r', '\n', '\r', '\n'};
  private static final Duration RAW_TIMEOUT = Duration.ofSeconds(10);

  private final int port;
  private final String baseUrl;
  private final Contract contract;
  private final RestTestClient client;

  public Http(int port, Contract contract) {
    this.port = port;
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

  /**
   * Sends a GET to a link as the server wrote it. The test client encodes a string as a URI
   * template, {@code %} included, so a link with an escaped character goes as a {@link URI}.
   */
  public Response get(URI link, String... headers) {
    return send(client.method(HttpMethod.GET).uri(link), link.toString(), null, headers);
  }

  public Response send(HttpMethod method, String path, String body, String... headers) {
    return send(client.method(method).uri(path), path, body, headers);
  }

  private Response send(
      RestTestClient.RequestBodySpec request, String path, String body, String... headers) {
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

  /**
   * Sends a request on a socket with the query as written, because the test client refuses a bad
   * escape such as {@code %zz}. The headers are name and value pairs.
   */
  public Response sendRaw(
      HttpMethod method, String path, String query, byte[] body, String... headers) {
    return sendRaw(method.name(), path, query, body, headers);
  }

  /** For a method name in lower case: {@link HttpMethod#valueOf} gives {@code GET} for it. */
  public Response sendRaw(
      String method, String path, String query, byte[] body, String... headers) {
    HttpHeaders sent = new HttpHeaders();
    for (int i = 0; i < headers.length; i += 2) {
      sent.add(headers[i], headers[i + 1]);
    }
    String target = UriComponentsBuilder.fromPath(path).query(query).build().toUriString();
    byte[] answer;
    try (Socket socket = new Socket("localhost", port)) {
      socket.setSoTimeout((int) RAW_TIMEOUT.toMillis());
      OutputStream out = socket.getOutputStream();
      out.write(requestHead(method, target, sent, body));
      if (body != null) {
        out.write(body);
      }
      out.flush();
      answer = socket.getInputStream().readAllBytes();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    Response response = parse(answer);
    checkSuiteRules(path, sent, response);
    return response;
  }

  private byte[] requestHead(String method, String target, HttpHeaders sent, byte[] body) {
    StringBuilder head = new StringBuilder();
    head.append(method).append(' ').append(target).append(" HTTP/1.1\r\n");
    head.append(HttpHeaders.HOST).append(": localhost:").append(port).append("\r\n");
    head.append(HttpHeaders.CONNECTION).append(": close\r\n");
    sent.forEach((name, values) ->
        values.forEach(value -> head.append(name).append(": ").append(value).append("\r\n")));
    if (body != null) {
      head.append(HttpHeaders.CONTENT_LENGTH).append(": ").append(body.length).append("\r\n");
    }
    head.append("\r\n");
    return head.toString().getBytes(StandardCharsets.ISO_8859_1);
  }

  private static Response parse(byte[] answer) {
    int headEnd = indexOf(answer, HEAD_END, 0);
    String[] lines = new String(answer, 0, headEnd, StandardCharsets.ISO_8859_1).split("\r\n");
    int status = Integer.parseInt(lines[0].split(" ")[1]);
    HttpHeaders headers = new HttpHeaders();
    for (int i = 1; i < lines.length; i++) {
      int colon = lines[i].indexOf(':');
      headers.add(lines[i].substring(0, colon).trim(), lines[i].substring(colon + 1).trim());
    }
    byte[] content = Arrays.copyOfRange(answer, headEnd + HEAD_END.length, answer.length);
    if ("chunked".equalsIgnoreCase(headers.getFirst(HttpHeaders.TRANSFER_ENCODING))) {
      content = dechunk(content);
    }
    return new Response(
        HttpStatusCode.valueOf(status), headers, new String(content, StandardCharsets.UTF_8));
  }

  /** The body of a chunked transfer (RFC 9112 section 7.1). The answer has no trailer field. */
  private static byte[] dechunk(byte[] chunked) {
    ByteArrayOutputStream body = new ByteArrayOutputStream();
    int position = 0;
    while (true) {
      int sizeEnd = indexOf(chunked, LINE_END, position);
      String sizeLine =
          new String(chunked, position, sizeEnd - position, StandardCharsets.US_ASCII);
      int size = Integer.parseInt(sizeLine.split(";")[0].trim(), 16);
      if (size == 0) {
        return body.toByteArray();
      }
      body.write(chunked, sizeEnd + LINE_END.length, size);
      position = sizeEnd + LINE_END.length + size + LINE_END.length;
    }
  }

  private static int indexOf(byte[] data, byte[] pattern, int from) {
    for (int i = from; i <= data.length - pattern.length; i++) {
      if (Arrays.equals(data, i, i + pattern.length, pattern, 0, pattern.length)) {
        return i;
      }
    }
    throw new AssertionError("The answer is not complete.");
  }

  private void checkSuiteRules(String path, HttpHeaders sent, Response response) {
    List<String> cookies = response.headerValues(HttpHeaders.SET_COOKIE);
    assertThat(cookies).as("no server-side session").noneMatch(c -> c.startsWith("JSESSIONID"));

    SecurityHeaderValues.ON_EVERY_ANSWER.forEach(
        (name, value) -> assertThat(response.headerValues(name)).as(name).containsExactly(value));
    assertThat(response.headerValues(SecurityHeaderValues.WRITTEN_BY_THE_PROXY))
        .as(SecurityHeaderValues.WRITTEN_BY_THE_PROXY)
        .isEmpty();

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
