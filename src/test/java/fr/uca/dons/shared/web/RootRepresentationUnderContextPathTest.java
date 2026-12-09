package fr.uca.dons.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import fr.uca.dons.support.Http;
import fr.uca.dons.support.Req;
import java.net.URI;
import org.junit.jupiter.api.Test;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;

@Req("T-06")
@TestPropertySource(properties = "server.servlet.context-path=/dons")
class RootRepresentationUnderContextPathTest extends RootRepresentationTest {

  @Test
  @Req({"T-06", "T-09"})
  void followsTheCurieToTheRelationPageUnderTheContextPath() {
    URI relationPage = relationPageOfTheCurie(asCamille(MediaTypes.HAL_JSON_VALUE), "me");

    Http.Response page = http.get(relationPage.getRawPath(), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(relationPage.getRawPath()).startsWith("/dons/");
    assertThat(page.code()).isEqualTo(200);
    assertThat(page.contentType().equalsTypeAndSubtype(MediaType.TEXT_HTML)).isTrue();
    assertThat(page.body()).contains("<h1>Utilisateur authentifié</h1>");
  }

  @Test
  @Req({"T-06", "F-14"})
  void returnsTheLoginAndRegistrationLinksUnderTheContextPathForAnAnonymousBrowser() {
    Http.Response page = http.get(contract.path("root"), HttpHeaders.ACCEPT, BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("public, max-age=300");
    assertThat(page.headerValues(HttpHeaders.SET_COOKIE)).isEmpty();
    assertThat(page.body())
        .containsOnlyOnce("<a href=\"" + http.url("/dons/login") + "\">")
        .containsOnlyOnce("<a href=\"" + http.url("/dons/users/form") + "\">")
        .doesNotContain("_csrf");
  }

  @Test
  @Req({"T-06", "F-14"})
  void returnsTheProfileLinkAndTheLogoutActionUnderTheContextPathForAnAuthenticatedBrowser() {
    Http.Response page = asCamille(BROWSER_ACCEPT);

    assertThat(page.code()).isEqualTo(200);
    assertThat(page.headerValues(HttpHeaders.CACHE_CONTROL)).containsExactly("private, no-store");
    assertThat(page.body())
        .containsOnlyOnce("<a href=\"" + http.url("/dons/me") + "\">")
        .containsOnlyOnce("<form method=\"post\" action=\"" + http.url("/dons/logout") + "\">");
  }
}
