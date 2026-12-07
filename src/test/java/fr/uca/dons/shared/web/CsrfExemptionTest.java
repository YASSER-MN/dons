package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Req;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.web.util.matcher.RequestMatcher;

class CsrfExemptionTest {

  private final RequestMatcher exempt = SecurityConfig.csrfExemption();

  @ParameterizedTest
  @ValueSource(strings = {"foo", "application/", ";", "text/plain; charset"})
  @Req("S-02")
  void requiresATokenWhenTheContentTypeDoesNotParse(String contentType) {
    assertThat(exempt.matches(post(contentType))).isFalse();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "application/x-www-form-urlencoded",
        "APPLICATION/X-WWW-FORM-URLENCODED",
        "Multipart/Form-Data; boundary=x",
        "text/plain;charset=UTF-8",
        " text/plain "
      })
  @Req("S-02")
  void ignoresCaseAndParametersOfTheContentType(String contentType) {
    assertThat(exempt.matches(post(contentType))).isFalse();
  }

  @Test
  @Req("S-02")
  void requiresATokenWhenAPostHasNoContentType() {
    assertThat(exempt.matches(post(null))).isFalse();
  }

  @Test
  @Req("S-02")
  void exemptsAJsonPostWithNoAuthCookie() {
    assertThat(exempt.matches(post("application/json"))).isTrue();
    assertThat(exempt.matches(post("application/json; charset=UTF-8"))).isTrue();
  }

  @Test
  @Req("S-02")
  void requiresATokenWhenAJsonPostCarriesTheAuthCookie() {
    MockHttpServletRequest request = post("application/json");
    request.setCookies(new Cookie(Credentials.AUTH_COOKIE, "any"));

    assertThat(exempt.matches(request)).isFalse();
  }

  private static MockHttpServletRequest post(String contentType) {
    MockHttpServletRequest request = new MockHttpServletRequest("POST", "/");
    if (contentType != null) {
      request.addHeader("Content-Type", contentType);
    }
    return request;
  }
}
