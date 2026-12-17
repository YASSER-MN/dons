package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Req;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.accept.ContentNegotiationManager;

class SecurityErrorsTest {

  private final SecurityErrors errors =
      new SecurityErrors(
          new Representations(new ContentNegotiationManager()), target -> URI.create("/login"));

  @Test
  @Req({"H-12", "H-13"})
  void sends401WithTheChallengeAndNoMessageText() throws IOException {
    MockHttpServletResponse response = new MockHttpServletResponse();

    errors.commence(
        new MockHttpServletRequest(), response, new BadCredentialsException("secret-detail"));

    assertThat(response.getStatus()).isEqualTo(401);
    assertThat(response.getErrorMessage()).isNull();
    assertThat(response.getHeader(HttpHeaders.WWW_AUTHENTICATE))
        .isEqualTo("Basic realm=\"dons\", charset=\"UTF-8\"");
  }

  @Test
  @Req({"H-12", "S-06"})
  void redirectsABrowserToTheLoginPageWithThePathOnlyWhenTheQueryIsNotValidlyEncoded()
      throws IOException {
    List<String> targets = new ArrayList<>();
    SecurityErrors recording = recordingIn(targets);
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/me");
    request.setQueryString("x=%zz");
    request.addHeader(HttpHeaders.ACCEPT, MediaType.TEXT_HTML_VALUE);
    MockHttpServletResponse response = new MockHttpServletResponse();

    recording.commence(request, response, new BadCredentialsException("secret-detail"));

    assertThat(response.getStatus()).isEqualTo(303);
    assertThat(response.getHeader(HttpHeaders.LOCATION)).isEqualTo("/login");
    assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
    assertThat(targets).containsExactly("/me");
  }

  /** A redirect does not repeat the write: the visitor comes back to the page of the form. */
  @Test
  @Req("H-12")
  void redirectsABrowserFormPostToTheLoginPage() throws IOException {
    List<String> targets = new ArrayList<>();
    SecurityErrors recording = recordingIn(targets);
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/users/form");
    request.setQueryString("step=2");
    request.setContentType(MediaType.APPLICATION_FORM_URLENCODED_VALUE);
    request.addHeader(HttpHeaders.ACCEPT, MediaType.TEXT_HTML_VALUE);
    MockHttpServletResponse response = new MockHttpServletResponse();

    recording.commence(request, response, new BadCredentialsException("secret-detail"));

    assertThat(response.getStatus()).isEqualTo(303);
    assertThat(response.getHeader(HttpHeaders.LOCATION)).isEqualTo("/login");
    assertThat(response.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
    assertThat(response.getHeader(HttpHeaders.WWW_AUTHENTICATE)).isNull();
    assertThat(targets).containsExactly("/users/form?step=2");
  }

  @Test
  void keepsTheQueryOfAFormPostInTheLoginTarget() throws IOException {
    List<String> targets = new ArrayList<>();
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/users/form");
    request.setQueryString("city=Le%20Puy&zone=43");
    request.setContentType(MediaType.APPLICATION_FORM_URLENCODED_VALUE);
    request.addHeader(HttpHeaders.ACCEPT, MediaType.TEXT_HTML_VALUE);

    recordingIn(targets)
        .commence(
            request, new MockHttpServletResponse(), new BadCredentialsException("secret-detail"));

    assertThat(targets).containsExactly("/users/form?city=Le%20Puy&zone=43");
  }

  @Test
  @Req({"S-02", "H-13"})
  void sends403WithNoMessageTextAndNoChallenge() throws IOException {
    MockHttpServletResponse response = new MockHttpServletResponse();

    errors.handle(
        new MockHttpServletRequest(), response, new AccessDeniedException("secret-detail"));

    assertThat(response.getStatus()).isEqualTo(403);
    assertThat(response.getErrorMessage()).isNull();
    assertThat(response.getHeaderNames()).doesNotContain(HttpHeaders.WWW_AUTHENTICATE);
  }

  private static SecurityErrors recordingIn(List<String> targets) {
    return new SecurityErrors(
        new Representations(new ContentNegotiationManager()),
        target -> {
          targets.add(target);
          return URI.create("/login");
        });
  }
}
