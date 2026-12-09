package fr.uca.dons.identity.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestApplication;
import fr.uca.dons.support.TestUsers;
import org.junit.jupiter.api.Test;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.HttpHeaders;

class StatelessTest extends FunctionalTest {

  @Test
  @Req("T-04")
  void acceptsTheCookieOfOneInstanceOnASecondInstanceWithTheSameKey() {
    String cookie = TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE));

    try (ConfigurableApplicationContext second = start()) {
      Http.Response answer =
          TestApplication.http(second).get(contract.path("me"), HttpHeaders.COOKIE, cookie);

      assertThat(answer.code()).isEqualTo(307);
      assertThat(answer.header(HttpHeaders.LOCATION))
          .endsWith(contract.path("user", TestUsers.CAMILLE_ID));
      assertThat(answer.headerValues(HttpHeaders.SET_COOKIE)).isEmpty();
    }
  }

  @Test
  @Req("T-04")
  void refusesACookieSignedWithAnotherKey() {
    String cookie = TestUsers.authCookie(TestUsers.login(http, contract, TestUsers.CAMILLE));

    try (ConfigurableApplicationContext other =
        start("--dons.auth.key=another-test-key-not-a-secret-0123456789")) {
      Http.Response answer =
          TestApplication.http(other).get(contract.path("me"), HttpHeaders.COOKIE, cookie);

      assertThat(answer.code()).isEqualTo(401);
      assertThat(answer.headerValues(HttpHeaders.LOCATION)).isEmpty();
      assertThat(answer.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("no-store");
      assertThat(answer.headerValues(HttpHeaders.SET_COOKIE))
          .singleElement()
          .asString()
          .startsWith(Http.AUTH_COOKIE + "=; ");
    }
  }

  private ConfigurableApplicationContext start(String... otherArguments) {
    String[] arguments = new String[otherArguments.length + 2];
    arguments[0] = "--spring.profiles.active=test";
    arguments[1] = "--server.servlet.context-path=" + contextPath();
    System.arraycopy(otherArguments, 0, arguments, 2, otherArguments.length);
    return TestApplication.start(arguments);
  }
}
