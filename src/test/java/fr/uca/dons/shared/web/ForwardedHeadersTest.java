package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import fr.uca.dons.support.FunctionalTest;
import fr.uca.dons.support.Http;
import fr.uca.dons.support.Refusals;
import fr.uca.dons.support.Req;
import fr.uca.dons.support.TestApplication;
import fr.uca.dons.support.TestUsers;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.web.util.UriComponentsBuilder;

/** The test client connects from loopback, which Tomcat trusts as a proxy by default. */
class ForwardedHeadersTest extends FunctionalTest {

  private static final String[] PROXY_HEADERS = {
    "X-Forwarded-Proto", "https", "X-Forwarded-Host", "dons.example", "X-Forwarded-Port", "8443"
  };

  @Test
  @Req("T-05")
  void linksAndRedirectsUseThePublicPort() {
    Http.Response root = rootThroughTheProxy(http);
    Http.Response loggedIn = TestUsers.login(http, contract, TestUsers.CAMILLE, PROXY_HEADERS);
    Http.Response anonymous =
        http.get(contract.path("me"), withProxyHeaders(HttpHeaders.ACCEPT, BROWSER_ACCEPT));

    assertThat(root.code()).isEqualTo(200);
    assertThat(selfLink(root)).isEqualTo(publicUrl("root"));
    assertThat(loggedIn.code()).isEqualTo(303);
    assertThat(loggedIn.header(HttpHeaders.LOCATION)).isEqualTo(publicUrl("root"));
    assertThat(anonymous.code()).isEqualTo(303);
    assertThat(anonymous.header(HttpHeaders.LOCATION))
        .isEqualTo(Refusals.loginWithRef(publicUrl("login"), contract.path("me")));
  }

  @Test
  @Req({"T-05", "S-08"})
  void cookiesFollowThePublicScheme() {
    Http.Response form =
        http.get(contract.path("login"), withProxyHeaders(HttpHeaders.ACCEPT, BROWSER_ACCEPT));
    Http.Response loggedIn = TestUsers.login(http, contract, TestUsers.CAMILLE, PROXY_HEADERS);

    assertThat(form.code()).isEqualTo(200);
    assertThat(form.setCookie(Http.CSRF_COOKIE)).contains("; Secure").doesNotContain("Domain");
    assertThat(loggedIn.code()).isEqualTo(303);
    assertThat(loggedIn.setCookie(Http.AUTH_COOKIE)).contains("; Secure").doesNotContain("Domain");
  }

  @Test
  @Req("T-05")
  void ignoresTheHeadersWhenTheSettingIsNone() {
    assertIgnoresTheHeaders("--server.request.header.forwarded.strategy=none");
  }

  /** 192.0.2.1 is an address for documentation (RFC 5737): no request comes from it. */
  @Test
  @Req("T-05")
  void ignoresTheHeadersOfAnUntrustedProxy() {
    assertIgnoresTheHeaders("--server.tomcat.remoteip.internal-proxies=192.0.2.1/32");
  }

  private void assertIgnoresTheHeaders(String setting) {
    try (ConfigurableApplicationContext context =
        TestApplication.start("--spring.profiles.active=test", setting)) {
      Http direct = TestApplication.http(context);

      Http.Response root = rootThroughTheProxy(direct);
      Http.Response loggedIn = TestUsers.login(direct, contract, TestUsers.CAMILLE, PROXY_HEADERS);

      assertThat(root.code()).isEqualTo(200);
      assertThat(selfLink(root)).isEqualTo(direct.url(contract.path("root")));
      assertThat(loggedIn.code()).isEqualTo(303);
      assertThat(loggedIn.header(HttpHeaders.LOCATION))
          .isEqualTo(direct.url(contract.path("root")));
      assertThat(loggedIn.setCookie(Http.AUTH_COOKIE)).doesNotContain("Secure");
    }
  }

  private Http.Response rootThroughTheProxy(Http application) {
    return application.get(
        contract.path("root"), withProxyHeaders(HttpHeaders.ACCEPT, MediaTypes.HAL_JSON_VALUE));
  }

  private static String[] withProxyHeaders(String name, String value) {
    return Stream.concat(Stream.of(name, value), Stream.of(PROXY_HEADERS)).toArray(String[]::new);
  }

  private String publicUrl(String row) {
    return UriComponentsBuilder.newInstance()
        .scheme("https")
        .host("dons.example")
        .port(8443)
        .path(contract.path(row))
        .toUriString();
  }

  private static String selfLink(Http.Response page) {
    return JsonPath.read(page.body(), "$._links.self.href");
  }
}
