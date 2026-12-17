package fr.uca.dons.support;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

/** The users of db/testdata, with the passwords that their stored hashes come from. */
public final class TestUsers {

  /** A fixture user: the username and the password in clear text. */
  public record Account(String username, String password) {

    /** The value of an Authorization header with these credentials (RFC 7617). */
    public String basic() {
      return basic(password);
    }

    public String basic(String anotherPassword) {
      return "Basic "
          + HttpHeaders.encodeBasicAuth(username, anotherPassword, StandardCharsets.UTF_8);
    }
  }

  public static final Account CAMILLE = new Account("camille", "camille-password");

  /** A password with characters outside ASCII. */
  public static final Account DOMINIQUE = new Account("dominique", "mot-de-passe-été");

  /** The id of camille in db/testdata. */
  public static final String CAMILLE_ID = "3f6c1c52-9a47-4c0e-8a0b-2d1e5f7a9b01";

  /** The id of dominique in db/testdata. */
  public static final String DOMINIQUE_ID = "8d2e4b6a-1c3f-4e5d-9b7a-6f8e0d2c4a02";

  /** The password of each user that {@link #register} creates. */
  public static final String REGISTERED_PASSWORD = "registered-password";

  /** A user that a test registered through the API, with the id of its profile URL. */
  public record Registered(Account account, String id) {}

  /** The hidden field of a POST form; its first group is the token. */
  public static final Pattern CSRF_FIELD =
      Pattern.compile("<input type=\"hidden\" name=\"_csrf\" value=\"([^\"]+)\">");

  /**
   * What a browser keeps of a form page: the CSRF cookie, the token of the hidden field and the
   * page, with the other hidden fields.
   */
  public record OpenForm(String cookie, String token, String page) {}

  private TestUsers() {}

  public static OpenForm openLoginForm(Http http, Contract contract) {
    return openForm(http, contract.path("login"));
  }

  /** Reads the page of a form as a browser does. The other headers are name and value pairs. */
  public static OpenForm openForm(Http http, String path, String... otherHeaders) {
    List<String> headers =
        new ArrayList<>(List.of(HttpHeaders.ACCEPT, FunctionalTest.BROWSER_ACCEPT));
    headers.addAll(List.of(otherHeaders));
    Http.Response page = http.get(path, headers.toArray(String[]::new));
    Matcher field = CSRF_FIELD.matcher(page.body());
    if (!field.find()) {
      throw new AssertionError("The page has no hidden CSRF field.");
    }
    String cookie = page.header(HttpHeaders.SET_COOKIE);
    return new OpenForm(cookie.substring(0, cookie.indexOf(';')), field.group(1), page.body());
  }

  /**
   * Sends the login form as a browser does, with the fields of the page. The other headers are name
   * and value pairs.
   */
  public static Http.Response login(
      Http http, Contract contract, Account account, String... otherHeaders) {
    return login(http, contract, openLoginForm(http, contract), account, otherHeaders);
  }

  public static Http.Response login(
      Http http, Contract contract, OpenForm open, Account account, String... otherHeaders) {
    List<String> headers =
        new ArrayList<>(
            List.of(
                HttpHeaders.CONTENT_TYPE,
                MediaType.APPLICATION_FORM_URLENCODED_VALUE,
                HttpHeaders.ACCEPT,
                FunctionalTest.BROWSER_ACCEPT,
                HttpHeaders.COOKIE,
                open.cookie()));
    headers.addAll(List.of(otherHeaders));
    return http.send(
        HttpMethod.POST,
        contract.path("login"),
        fields(
            "_csrf",
            open.token(),
            "remember-me",
            "true",
            "username",
            account.username(),
            "password",
            account.password()),
        headers.toArray(String[]::new));
  }

  /** The username rule leaves 17 characters to the prefix. */
  public static String newUsername(String prefix) {
    return prefix + "-" + UUID.randomUUID().toString().substring(0, 12);
  }

  /**
   * Registers a new user with a {@link #newUsername new username}, so that no other test reads the
   * rows that this user owns.
   */
  public static Registered register(Http http, Contract contract, String prefix) {
    String username = newUsername(prefix);
    Http.Response created =
        http.send(
            HttpMethod.POST,
            contract.path("users"),
            """
            {"username": "%s", "displayName": "%s", "password": "%s"}
            """
                .formatted(username, username, REGISTERED_PASSWORD),
            HttpHeaders.CONTENT_TYPE,
            MediaType.APPLICATION_JSON_VALUE);
    if (created.code() != 201) {
      throw new AssertionError("The registration of " + username + " gave " + created.code());
    }
    String profile = URI.create(created.header(HttpHeaders.LOCATION)).getPath();
    return new Registered(
        new Account(username, REGISTERED_PASSWORD), contract.variables("user", profile).get("id"));
  }

  /** The name and value pair of the authentication cookie that a login answer sets. */
  public static String authCookie(Http.Response login) {
    List<String> cookies =
        login.headerValues(HttpHeaders.SET_COOKIE).stream()
            .filter(cookie -> cookie.startsWith(Http.AUTH_COOKIE + "="))
            .toList();
    if (cookies.size() != 1) {
      throw new AssertionError("Expected one authentication cookie, found " + cookies.size());
    }
    return cookies.get(0).substring(0, cookies.get(0).indexOf(';'));
  }

  /** A body of the type application/x-www-form-urlencoded from name and value pairs. */
  public static String fields(String... pairs) {
    StringBuilder body = new StringBuilder();
    for (int i = 0; i < pairs.length; i += 2) {
      body.append(i == 0 ? "" : "&")
          .append(URLEncoder.encode(pairs[i], StandardCharsets.UTF_8))
          .append('=')
          .append(URLEncoder.encode(pairs[i + 1], StandardCharsets.UTF_8));
    }
    return body.toString();
  }
}
